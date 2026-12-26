package com.growthon.gonggwasa.domain.activity.dto;

import com.growthon.gonggwasa.domain.activity.entity.ActivityLog;
import com.growthon.gonggwasa.domain.activity.type.Classification;
import com.growthon.gonggwasa.domain.activity.type.ClassificationSource;
import java.time.Instant;

public record ActivityResponse(
        Long id,
        String eventId,
        Long deviceId,
        String appId,
        String appName,
        Instant startedAt,
        Instant endedAt,
        long durationSeconds,
        Classification autoClassification,
        Classification userClassification,
        Classification effectiveClassification,
        ClassificationSource classificationSource,
        String reason,
        Instant confirmedAt,
        Long version,
        Long episodeId
) {
    public static ActivityResponse from(ActivityLog a) {
        return new ActivityResponse(
                a.getId(),
                a.getEventId(),
                a.getDeviceId(),
                a.getAppId(),
                a.getAppName(),
                a.getStartedAt(),
                a.getEndedAt(),
                a.durationSeconds(),
                a.getAutoClassification(),
                a.getUserClassification(),
                a.getEffectiveClassification(),
                a.getClassificationSource(),
                a.getClassificationReason(),
                a.getConfirmedAt(),
                a.getVersion(),
                a.getEpisodeId()
        );
    }
}
