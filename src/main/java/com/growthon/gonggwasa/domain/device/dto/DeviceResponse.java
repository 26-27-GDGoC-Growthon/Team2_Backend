package com.growthon.gonggwasa.domain.device.dto;

import com.growthon.gonggwasa.domain.device.entity.Device;
import com.growthon.gonggwasa.domain.device.type.DevicePlatform;
import com.growthon.gonggwasa.domain.device.type.DeviceStatus;
import com.growthon.gonggwasa.domain.device.type.SensorState;
import java.time.Instant;

public record DeviceResponse(
        Long id,
        String deviceName,
        DevicePlatform platform,
        String helperVersion,
        Instant lastSeenAt,
        Instant createdAt,
        DeviceStatus status,
        SensorState sensorState,
        Boolean vibrationSupported,
        Instant hiddenAt,
        String siteReadStatus
) {
    public static DeviceResponse of(Device device, DeviceStatus status) {
        return new DeviceResponse(
                device.getId(),
                device.getDeviceName(),
                device.getPlatform(),
                device.getHelperVersion(),
                device.getLastSeenAt(),
                device.getCreatedAt(),
                status,
                device.getSensorState(),
                device.getVibrationSupported(),
                device.getHiddenAt(),
                device.getSiteReadStatus()
        );
    }
}
