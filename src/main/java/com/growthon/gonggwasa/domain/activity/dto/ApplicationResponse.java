package com.growthon.gonggwasa.domain.activity.dto;

import java.time.Instant;

public record ApplicationResponse(
        String appId,
        String appName,
        Instant firstSeenAt,
        Instant lastSeenAt,
        int recordCount,
        long totalSeconds
) {
}
