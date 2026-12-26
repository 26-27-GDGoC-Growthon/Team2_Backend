package com.growthon.gonggwasa.domain.notification.dto;

import com.growthon.gonggwasa.domain.notification.type.NotificationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record NotificationRequest(
        @NotBlank(message = "이벤트 ID를 입력해 주세요.")
        @Size(max = 64, message = "이벤트 ID는 64자 이하여야 합니다.")
        String eventId,

        @NotNull(message = "알림 종류를 입력해 주세요.")
        NotificationType notificationType,

        Long activityId,

        @NotNull(message = "알림 시각을 입력해 주세요.")
        Instant occurredAt,

        Instant respondedAt
) {
}
