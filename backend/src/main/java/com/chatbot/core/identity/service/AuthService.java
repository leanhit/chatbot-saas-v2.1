package com.chatbot.core.identity.service;

import com.chatbot.core.identity.constants.IdentityConstants;
import com.chatbot.core.identity.dto.*;
import com.chatbot.core.identity.exception.*;
import com.chatbot.core.identity.mapper.AuthUserMapper;
import com.chatbot.core.user.model.SystemRole;
import com.chatbot.core.user.exception.UserNotFoundException;
import com.chatbot.core.identity.model.RefreshToken;
import com.chatbot.core.user.repository.AuthRepository;
import com.chatbot.core.identity.security.CustomUserDetails;
import com.chatbot.core.user.model.User;
import com.chatbot.core.user.service.UserService;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;


@Service
@RequiredArgsConstructor
@Slf4j
@Validated
public class AuthService implements UserDetailsService {

    private static final Object REGISTRATION_LOCK = new Object();

    private final AuthRepository authRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserService userService;
    private final AuditService auditService;
    private final RateLimitService rateLimitService;
    private final RefreshTokenService refreshTokenService;
    private final TwoFactorService twoFactorService;
    private final AuthUserMapper authUserMapper;
    private final UserAddressProvisioner userAddressProvisioner;

    @Override
    @Cacheable(value = "userSessions", key = "#email")
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = authRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException(IdentityConstants.USER_NOT_FOUND + ": " + email));

        return new CustomUserDetails(user);
    }

    @Transactional(value = "userTransactionManager", rollbackFor = Exception.class)
    public UserResponse register(RegisterRequest request) {
        
        // Validate password confirmation
        if (!request.password().equals(request.confirmPassword())) {
            throw new ValidationException(IdentityConstants.PASSWORD_MISMATCH);
        }

        if (authRepository.existsByEmail(request.email())) {
            auditService.logRegistrationFailure(request.email(), "Email already exists");
            throw new EmailAlreadyExistsException(IdentityConstants.EMAIL_ALREADY_EXISTS);
        }

        User savedUser;
        synchronized (REGISTRATION_LOCK) {
            boolean isFirstUser = authRepository.count() == 0;

            // tạo User entity
            User userEntity = User.builder()
                    .email(request.email())
                    .password(passwordEncoder.encode(request.password()))
                    .systemRole(isFirstUser ? SystemRole.ADMIN : SystemRole.USER)
                    .build();

            // tạo UserProfile với cascade relationship
            com.chatbot.core.user.profile.UserProfile userProfile =
                com.chatbot.core.user.profile.UserProfile.builder()
                    .user(userEntity)
                    .build();

            userEntity.setProfile(userProfile);
            savedUser = authRepository.save(userEntity);
        }
        
        // tạo address sau khi commit, async — AddressService dùng sharedTransactionManager,
        // không thể chạy lồng trong userTransactionManager (hai JpaTransactionManager share cùng DataSource)
        final Long registeredUserId = savedUser.getId();
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                new org.springframework.transaction.support.TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        userAddressProvisioner.provisionDefaultAddress(registeredUserId);
                    }
                });
        } else {
            userAddressProvisioner.provisionDefaultAddress(registeredUserId);
        }

        String token = jwtService.generateToken(savedUser.getEmail());
        
        // Create refresh token
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(savedUser);

        AuthUserResponse userDto = authUserMapper.toResponse(savedUser);

        auditService.logRegistrationSuccess(savedUser.getEmail());
        
        return new UserResponse(token, refreshToken.getToken(), userDto);
    }

    public UserResponse login(LoginRequest request) {
        // Check rate limiting
        if (!rateLimitService.isLoginAllowed(request.email())) {
            auditService.logLoginFailure(request.email(), "Rate limit exceeded");
            throw new AuthenticationException("Too many login attempts. Please try again after " + 
                rateLimitService.getTimeUntilReset(request.email()) + " minutes");
        }

        User user = authRepository.findByEmail(request.email())
                .orElseThrow(() -> {
                    auditService.logLoginFailure(request.email(), "User not found");
                    throw new UserNotFoundException(IdentityConstants.USER_NOT_FOUND);
                });

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            auditService.logLoginFailure(request.email(), "Invalid password");
            throw new AuthenticationException(IdentityConstants.INVALID_CREDENTIALS);
        }

        // 2FA: if enabled, require a valid TOTP code
        if (twoFactorService.isEnabled(user)) {
            if (request.totpCode() == null || request.totpCode().isBlank()) {
                auditService.logLoginFailure(request.email(), "2FA code required");
                throw new AuthenticationException("2FA_REQUIRED");
            }
            if (!twoFactorService.verifyCode(user.getTotpSecret(), request.totpCode())) {
                auditService.logLoginFailure(request.email(), "Invalid 2FA code");
                throw new AuthenticationException("Invalid 2FA code");
            }
        }

        // Reset rate limit on successful login
        rateLimitService.resetLoginAttempts(request.email());
        
        String token = jwtService.generateToken(user.getEmail());
        
        // Create refresh token
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(user);
        
        AuthUserResponse userDto = authUserMapper.toResponse(user);
        
        auditService.logLoginSuccess(user.getEmail());
        
        return new UserResponse(token, refreshToken.getToken(), userDto);
    }

    @CacheEvict(value = "userSessions", key = "#email")
    @Transactional(value = "userTransactionManager", rollbackFor = Exception.class)
    public UserResponse changePassword(String email, ChangePasswordRequest request) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new ValidationException(IdentityConstants.PASSWORD_MISMATCH);
        }

        User user = authRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException(IdentityConstants.USER_NOT_FOUND));

        if (!passwordEncoder.matches(request.oldPassword(), user.getPassword())) {
            auditService.logLoginFailure(email, "Invalid old password for password change");
            throw new AuthenticationException(IdentityConstants.INVALID_OLD_PASSWORD);
        }

        // Cập nhật mật khẩu mới
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        authRepository.save(user);

        // Revoke all existing tokens for this user
        refreshTokenService.deleteByUserId(user.getId());
        jwtService.revokeAllUserTokens(email);

        // --- TẠO LẠI TOKEN MỚI VÀ TRẢ VỀ GIỐNG LOGIN ---
        String newToken = jwtService.generateToken(user.getEmail());
        AuthUserResponse userDto = authUserMapper.toResponse(user);
        
        auditService.logPasswordChange(email);
        
        return new UserResponse(newToken, userDto);
    }

    @Caching(evict = {
        @CacheEvict(value = "userSessions", key = "#result.email"),
        @CacheEvict(value = "user-roles", key = "'admin:' + #result.email")
    })
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(value = "userTransactionManager", rollbackFor = Exception.class)
    public AuthUserResponse changeRole(Long userId, SystemRole newRole) {
        // 1. Tìm người dùng cần đổi role
        User user = authRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("Không tìm thấy người dùng với ID: " + userId));

        SystemRole oldRole = user.getSystemRole();

        // 2. Cập nhật role mới
        user.setSystemRole(newRole);
        authRepository.save(user);

        log.info("Admin đã thay đổi quyền của user {} thành {}", user.getEmail(), newRole);
        auditService.logRoleChange("admin", user.getEmail(), oldRole.name(), newRole.name());

        // 3. Trả về thông tin user sau khi cập nhật
        return authUserMapper.toResponse(user);
    }
    
    /**
     * Logout user by revoking token
     */
    public void logoutByToken(String token) {
        jwtService.revokeToken(token);
        // Extract email from token for audit logging
        try {
            String email = jwtService.extractEmail(token);
            auditService.logTokenRevocation(email, "User logout");
        } catch (Exception e) {
            log.warn("Could not extract email from token during logout: {}", e.getMessage());
        }
    }
    
    /**
     * Get remaining login attempts for user
     */
    public int getRemainingLoginAttempts(String email) {
        return rateLimitService.getRemainingAttempts(email);
    }

    @Transactional(value = "userTransactionManager", rollbackFor = Exception.class)
    public TokenRefreshResponse refreshToken(String refreshToken) {
        RefreshTokenService.RotationResult rotated =
                refreshTokenService.rotateRefreshToken(refreshToken);
        
        return new TokenRefreshResponse(
                rotated.accessToken(),
                rotated.refreshToken(),
                "Bearer",
                86400 // 24 hours in seconds
        );
    }

    @Transactional(value = "userTransactionManager", rollbackFor = Exception.class)
    public void logout(String email) {
        User user = authRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException(IdentityConstants.USER_NOT_FOUND + ": " + email));
        
        // Revoke refresh token
        refreshTokenService.deleteByUserId(user.getId());
        jwtService.revokeAllUserTokens(email);
        
        // Audit log
        auditService.logSecurityEvent("USER_LOGOUT", email, "User logged out successfully");
    }
}
