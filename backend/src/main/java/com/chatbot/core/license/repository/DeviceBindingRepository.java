package com.chatbot.core.license.repository;

import com.chatbot.core.license.model.DeviceBinding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

@Repository
public interface DeviceBindingRepository extends JpaRepository<DeviceBinding, Long> {

    List<DeviceBinding> findByUserId(Long userId);

    List<DeviceBinding> findByUserIdAndStatus(Long userId, String status);

    Optional<DeviceBinding> findByUserIdAndDeviceId(Long userId, String deviceId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DeviceBinding d WHERE d.userId = :userId AND d.deviceId = :deviceId")
    Optional<DeviceBinding> findByUserIdAndDeviceIdWithLock(
            @Param("userId") Long userId,
            @Param("deviceId") String deviceId);

    long countByUserIdAndStatus(Long userId, String status);
}
