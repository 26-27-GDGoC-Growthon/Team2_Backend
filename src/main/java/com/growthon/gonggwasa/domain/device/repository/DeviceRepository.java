package com.growthon.gonggwasa.domain.device.repository;

import com.growthon.gonggwasa.domain.device.entity.Device;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceRepository extends JpaRepository<Device, Long> {
    List<Device> findByUserIdAndRevokedAtIsNullOrderByCreatedAtDesc(Long userId);
    Optional<Device> findByIdAndUserIdAndRevokedAtIsNull(Long id, Long userId);
    Optional<Device> findByTokenHashAndRevokedAtIsNull(String tokenHash);
    /** 한 번이라도 Heartbeat를 보낸, 해제되지 않은 기기 */
    List<Device> findByRevokedAtIsNullAndLastSeenAtIsNotNull();
    long countByUserIdAndRevokedAtIsNull(Long userId);
}
