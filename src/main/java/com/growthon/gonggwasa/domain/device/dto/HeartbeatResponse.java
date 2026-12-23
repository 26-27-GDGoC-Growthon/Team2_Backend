package com.growthon.gonggwasa.domain.device.dto;

import com.growthon.gonggwasa.domain.device.type.DeviceStatus;
import java.time.Instant;

public record HeartbeatResponse(Instant serverTime, DeviceStatus status, boolean laptopConnected) {
}
