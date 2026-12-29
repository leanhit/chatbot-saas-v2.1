package com.chatbot.core.identity.service;

import com.chatbot.core.address.model.OwnerType;
import com.chatbot.core.address.service.AddressService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Tạo địa chỉ mặc định cho user sau khi đăng ký.
 * Chạy async trên taskExecutor vì AddressService dùng sharedTransactionManager
 * — không thể lồng trong userTransactionManager của AuthService.register
 * (hai JpaTransactionManager share cùng DataSource).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserAddressProvisioner {

    private final AddressService addressService;

    @Async("taskExecutor")
    public void provisionDefaultAddress(Long userId) {
        try {
            addressService.getOrCreateUserAddress(OwnerType.USER, userId);
        } catch (Exception e) {
            log.error("Không thể tạo địa chỉ trống cho user {}: {}", userId, e.getMessage());
        }
    }
}
