package com.growthon.gonggwasa.domain.episode.dto;

import com.growthon.gonggwasa.domain.activity.entity.ActivityLog;
import com.growthon.gonggwasa.domain.activity.type.Classification;
import java.time.Instant;

public record EpisodeActivityResponse(
        Long id,
        String appName,
        Instant startedAt,
        Instant endedAt,
        long durationSeconds,
        Classification effectiveClassification,
        Classification userClassification
) {
    public static EpisodeActivityResponse from(ActivityLog a) {
        return new EpisodeActivityResponse(a.getId(), a.getAppName(), a.getStartedAt(), a.getEndedAt(),
                a.durationSeconds(), a.getEffectiveClassification(), a.getUserClassification());
    }
}
