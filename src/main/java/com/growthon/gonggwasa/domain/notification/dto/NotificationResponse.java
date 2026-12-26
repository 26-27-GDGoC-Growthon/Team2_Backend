package com.growthon.gonggwasa.domain.notification.dto;

import com.growthon.gonggwasa.domain.notification.entity.NotificationEvent;
import com.growthon.gonggwasa.domain.notification.type.NotificationType;
import java.time.Instant;

public record NotificationResponse(
        Long id,
        String eventId,
        Long sessionId,
        Long activityId,
        NotificationType notificationType,
        Instant occurredAt,
        Instant respondedAt
) {
    public static NotificationResponse from(NotificationEvent e) {
        return new NotificationResponse(e.getId(), e.getEventId(), e.getSession().getId(), e.getActivityId(),
                e.getType(), e.getOccurredAt(), e.getRespondedAt());
    }
}
