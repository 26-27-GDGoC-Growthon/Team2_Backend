package com.growthon.gonggwasa.domain.device.service;

import com.growthon.gonggwasa.domain.device.entity.Device;
import com.growthon.gonggwasa.domain.device.repository.DeviceRepository;
import com.growthon.gonggwasa.domain.device.type.DeviceStatus;
import com.growthon.gonggwasa.domain.realtime.service.DevicePresence;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 하트비트가 끊긴 기기를 찾아 HELPER_DISCONNECTED를 알린다(20초마다). */
@Component
@RequiredArgsConstructor
public class DevicePresenceSweeper {
    private final DeviceRepository devices;
    private final DeviceService service;
    private final DevicePresence presence;

    @Scheduled(fixedDelay = 20_000)
    public void sweep() {
        for (Device d : devices.findByRevokedAtIsNullAndLastSeenAtIsNotNull()) {
            if (service.statusOf(d) == DeviceStatus.DISCONNECTED) {
                presence.lost(d.getUserId(), d.getId(), d.getPlatform().name());
            }
        }
    }
}
