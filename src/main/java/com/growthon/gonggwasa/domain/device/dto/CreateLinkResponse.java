package com.growthon.gonggwasa.domain.device.dto;

import java.time.Instant;

public record CreateLinkResponse(String requestId, String pollToken, String confirmCode, Instant expiresAt) {
}
