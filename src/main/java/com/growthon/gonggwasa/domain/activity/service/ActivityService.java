package com.growthon.gonggwasa.domain.activity.service;

import com.growthon.gonggwasa.domain.activity.dto.CreateActivityRequest;
import com.growthon.gonggwasa.domain.activity.dto.UpdateActivityRequest;
import com.growthon.gonggwasa.domain.activity.entity.ActivityLog;
import com.growthon.gonggwasa.domain.activity.exception.code.ActivityErrorCode;
import com.growthon.gonggwasa.domain.activity.repository.ActivityLogRepository;
import com.growthon.gonggwasa.domain.activity.type.Classification;
import com.growthon.gonggwasa.domain.episode.service.EpisodeService;
import com.growthon.gonggwasa.domain.realtime.service.RealtimeHub;
import com.growthon.gonggwasa.domain.realtime.type.RealtimeType;
import com.growthon.gonggwasa.domain.session.entity.StudySession;
import com.growthon.gonggwasa.domain.session.exception.code.SessionErrorCode;
import com.growthon.gonggwasa.domain.session.repository.StudySessionRepository;
import com.growthon.gonggwasa.global.exception.CustomException;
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
public class ActivityService {
    /** 수정이 아닌 새 기록을 겹침 검사할 때 넘기는 값. id는 1부터 시작하므로 어떤 기록과도 같지 않다. */
    private static final long NO_EXCLUDE = 0L;

    public record SavedActivity(ActivityLog log, boolean created) {}

    private final ActivityLogRepository activityRepository;
    private final StudySessionRepository sessionRepository;
    private final EpisodeService episodeService;
    private final Clock clock;
    private final RealtimeHub hub;

    /** eventId 기준으로 멱등하다. 다시 전송된 이벤트는 새로 저장하지 않고 기존 기록을 돌려준다. */
    @Transactional
    public SavedActivity record(Long userId, Long sessionId, Long deviceId, CreateActivityRequest request) {
        StudySession session = ownedSession(userId, sessionId);
        Optional<ActivityLog> existing = activityRepository.findByEventId(request.eventId());
        if (existing.isPresent()) {
            if (!existing.get().getSession().getId().equals(sessionId)) {
                throw new CustomException(ActivityErrorCode.ACTIVITY_EVENT_CONFLICT);
            }
            return new SavedActivity(existing.get(), false);
        }
        if (!session.isActive()) {
            throw new CustomException(SessionErrorCode.INVALID_SESSION_STATE);
        }
        Instant start = micros(request.startedAt());
        Instant end = micros(request.endedAt());
        // Helper가 시작 신호 직전부터 기록한 부분은 세션 시작 시각으로 잘라 저장한다.
        if (start.isBefore(session.getStartedAt())) {
            start = session.getStartedAt();
        }
        validateRange(sessionId, start, end, NO_EXCLUDE);

        ActivityLog saved;
        try {
            // event_id의 unique 제약이 동시에 들어온 같은 이벤트를 막는다. 클라이언트가 다시 보내면 위의 멱등 경로로 처리된다.
            saved = activityRepository.saveAndFlush(new ActivityLog(
                    request.eventId(), session, deviceId, request.appId(), request.appName(),
                    start, end, request.classification(), now()));
        } catch (DataIntegrityViolationException e) {
            throw new CustomException(ActivityErrorCode.ACTIVITY_EVENT_CONFLICT, e);
        }
        episodeService.link(sessionId, request.episodeKey(), saved);
        hub.publish(userId, RealtimeType.ACTIVITY_ENDED, sessionId,
                Map.of("activityId", saved.getId(), "classification", saved.getEffectiveClassification().name()));
        if (saved.getEffectiveClassification() == Classification.DISTRACTION_CANDIDATE) {
            hub.publish(userId, RealtimeType.DISTRACTION_DETECTED, sessionId, Map.of("activityId", saved.getId()));
        }
        return new SavedActivity(saved, true);
    }

    public List<ActivityLog> list(Long userId, Long sessionId) {
        ownedSession(userId, sessionId);
        return activityRepository.findBySessionIdOrderByStartedAtAsc(sessionId);
    }

    /** 사용자가 분류, 사유, 시각을 고친다. 고친 분류는 자동 분류보다 우선한다. */
    @Transactional
    public ActivityLog edit(Long userId, Long sessionId, Long id, UpdateActivityRequest request) {
        StudySession session = ownedSession(userId, sessionId);
        ActivityLog activity = activityRepository.findByIdAndSessionId(id, sessionId)
                .orElseThrow(() -> new CustomException(ActivityErrorCode.ACTIVITY_NOT_FOUND));
        Instant start = micros(request.startedAt());
        Instant end = micros(request.endedAt());
        if (start != null || end != null) {
            Instant newStart = start != null ? start : activity.getStartedAt();
            Instant newEnd = end != null ? end : activity.getEndedAt();
            // 사용자가 고치는 시각은 세션 범위 안이어야 한다. 진행 중인 세션의 위쪽 경계는 두지 않는다.
            if (newStart.isBefore(session.getStartedAt())
                    || (session.getEndedAt() != null && newEnd.isAfter(session.getEndedAt()))) {
                throw new CustomException(ActivityErrorCode.INVALID_ACTIVITY_TIME);
            }
            validateRange(sessionId, newStart, newEnd, id);
        }
        activity.applyUserEdit(request.classification(), request.reason(), start, end, now());
        ActivityLog saved = activityRepository.saveAndFlush(activity);
        hub.publish(userId, RealtimeType.ACTIVITY_UPDATED, sessionId, Map.of("activityId", saved.getId()));
        return saved;
    }

    /** 사용자의 모든 활동 기록을 지운다. 공부 세션은 남는다. */
    @Transactional
    public int deleteAll(Long userId) {
        return activityRepository.deleteAllByUser(userId);
    }

    // 다른 사용자의 세션은 403이 아니라 404로 응답한다.
    private StudySession ownedSession(Long userId, Long sessionId) {
        return sessionRepository.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new CustomException(SessionErrorCode.SESSION_NOT_FOUND));
    }

    private void validateRange(Long sessionId, Instant start, Instant end, Long excludeId) {
        if (!end.isAfter(start)) {
            throw new CustomException(ActivityErrorCode.INVALID_ACTIVITY_TIME);
        }
        if (activityRepository.existsOverlap(sessionId, start, end, excludeId)) {
            throw new CustomException(ActivityErrorCode.ACTIVITY_OVERLAP);
        }
    }

    // MySQL에 저장한 뒤 다시 조회해도 응답 시각이 같도록 마이크로초 단위로 맞춘다.
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private Instant micros(Instant t) {
        return t == null ? null : t.truncatedTo(ChronoUnit.MICROS);
    }
}
