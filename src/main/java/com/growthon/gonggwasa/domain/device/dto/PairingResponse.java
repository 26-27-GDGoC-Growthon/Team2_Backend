package com.growthon.gonggwasa.domain.device.dto;

import java.time.Instant;

public record PairingResponse(String code, Instant expiresAt) {
}
