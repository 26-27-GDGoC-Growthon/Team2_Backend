package com.growthon.gonggwasa.domain.notification.service;

import com.growthon.gonggwasa.domain.activity.exception.code.ActivityErrorCode;
import com.growthon.gonggwasa.domain.activity.repository.ActivityLogRepository;
import com.growthon.gonggwasa.domain.notification.dto.NotificationListResponse;
import com.growthon.gonggwasa.domain.notification.dto.NotificationRequest;
import com.growthon.gonggwasa.domain.notification.dto.NotificationResponse;
import com.growthon.gonggwasa.domain.notification.entity.NotificationEvent;
import com.growthon.gonggwasa.domain.notification.repository.NotificationEventRepository;
import com.growthon.gonggwasa.domain.realtime.service.RealtimeHub;
import com.growthon.gonggwasa.domain.realtime.type.RealtimeType;
import com.growthon.gonggwasa.domain.session.entity.StudySession;
import com.growthon.gonggwasa.domain.session.exception.code.SessionErrorCode;
import com.growthon.gonggwasa.domain.session.repository.StudySessionRepository;
import com.growthon.gonggwasa.global.exception.CustomException;
import com.growthon.gonggwasa.global.exception.code.CommonErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationEventService {
    public record SavedNotification(NotificationResponse notification, boolean created) {}

    private final NotificationEventRepository notificationRepository;
    private final StudySessionRepository sessionRepository;
    private final ActivityLogRepository activityRepository;
    private final Clock clock;
    private final RealtimeHub hub;

    /** 같은 eventId를 다시 보내면 새로 저장하지 않는다. respondedAt이 오면 응답 시각만 채운다. */
    @Transactional
    public SavedNotification record(Long userId, Long sessionId, NotificationRequest request) {
        StudySession session = ownedSession(userId, sessionId);
        if (request.activityId() != null
                && activityRepository.findByIdAndSessionId(request.activityId(), sessionId).isEmpty()) {
            throw new CustomException(ActivityErrorCode.ACTIVITY_NOT_FOUND);
        }
        Instant respondedAt = micros(request.respondedAt());
        Optional<NotificationEvent> existing = notificationRepository.findByEventId(request.eventId());
        if (existing.isPresent()) {
            NotificationEvent event = existing.get();
            if (!event.getSession().getId().equals(sessionId)) {
                throw new CustomException(CommonErrorCode.CONFLICT);
            }
            if (respondedAt != null) {
                event.respond(respondedAt);
            }
            return new SavedNotification(NotificationResponse.from(event), false);
        }
        NotificationEvent event = new NotificationEvent(request.eventId(), session, request.activityId(),
                request.notificationType(), micros(request.occurredAt()), micros(clock.instant()));
        if (respondedAt != null) {
            event.respond(respondedAt);
        }
        try {
            notificationRepository.saveAndFlush(event);
        } catch (DataIntegrityViolationException e) {
            // 같은 eventId가 동시에 들어온 경우. 다시 보내면 위의 멱등 경로로 처리된다.
            throw new CustomException(CommonErrorCode.CONFLICT, e);
        }
        hub.publish(userId, RealtimeType.DISTRACTION_ALERTED, sessionId,
                Map.of("notificationType", event.getType().name()));
        return new SavedNotification(NotificationResponse.from(event), true);
    }

    public NotificationListResponse list(Long userId, Long sessionId) {
        ownedSession(userId, sessionId);
        List<NotificationResponse> items = notificationRepository.findBySessionIdOrderByOccurredAtAsc(sessionId)
                .stream().map(NotificationResponse::from).toList();
        int responded = (int) items.stream().filter(i -> i.respondedAt() != null).count();
        return new NotificationListResponse(items.size(), responded, items);
    }

    // 다른 사용자의 세션은 403이 아니라 404로 응답한다.
    private StudySession ownedSession(Long userId, Long sessionId) {
        return sessionRepository.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new CustomException(SessionErrorCode.SESSION_NOT_FOUND));
    }

    // MySQL에 저장한 뒤 다시 조회해도 응답 시각이 같도록 마이크로초 단위로 맞춘다.
    private static Instant micros(Instant t) {
        return t == null ? null : t.truncatedTo(ChronoUnit.MICROS);
    }
}
