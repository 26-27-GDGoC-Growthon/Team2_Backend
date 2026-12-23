package com.growthon.gonggwasa.domain.device.dto;

import com.growthon.gonggwasa.domain.device.type.SensorState;
import jakarta.validation.constraints.Size;

public record HeartbeatRequest(
        @Size(max = 50) String helperVersion,
        SensorState sensor,
        Boolean vibration,
        Boolean hidden,
        @Size(max = 20) String siteRead
) {
}
