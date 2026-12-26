package com.growthon.gonggwasa.domain.notification.dto;

import java.util.List;

/** total: 알림 횟수, responded: 그중 사용자가 응답한 횟수 */
public record NotificationListResponse(int total, int responded, List<NotificationResponse> items) {
}
