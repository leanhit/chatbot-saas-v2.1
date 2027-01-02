package com.chatbot.core.identity.grpc;

import com.chatbot.core.identity.security.CustomUserDetails;
import com.chatbot.core.identity.service.AuthService;
import com.chatbot.core.identity.service.JwtService;
import com.chatbot.core.tenantgrpc.port.GrpcAuthenticatedPrincipal;
import com.chatbot.core.tenantgrpc.port.GrpcUserAuthenticator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class IdentityGrpcUserAuthenticator implements GrpcUserAuthenticator {

    private final JwtService jwtService;
    private final AuthService authService;

    @Override
    public Optional<GrpcAuthenticatedPrincipal> authenticate(String token) {
        String email = jwtService.extractEmail(token);
        if (email == null) {
            return Optional.empty();
        }

        CustomUserDetails userDetails = (CustomUserDetails) authService.loadUserByUsername(email);
        if (!jwtService.validateToken(token, userDetails)) {
            return Optional.empty();
        }

        return Optional.of(userDetails);
    }
}
