package com.growthon.gonggwasa.domain.device.dto;

import com.growthon.gonggwasa.domain.device.type.DevicePlatform;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ConfirmPairingRequest(
        @NotBlank @Size(max = 32) String code,
        @NotBlank @Size(max = 100) String deviceName,
        @NotNull DevicePlatform platform,
        @Size(max = 50) String helperVersion
) {
}
