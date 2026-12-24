package com.growthon.gonggwasa.domain.device.dto;

import com.growthon.gonggwasa.domain.device.type.DevicePlatform;
import java.time.Instant;

public record LinkInfoResponse(
        String status,
        String deviceName,
        DevicePlatform platform,
        String confirmCode,
        Instant expiresAt
) {
}
