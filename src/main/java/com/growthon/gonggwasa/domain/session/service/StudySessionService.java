package com.growthon.gonggwasa.domain.session.service;

import com.growthon.gonggwasa.domain.activity.entity.ActivityLog;
import com.growthon.gonggwasa.domain.activity.repository.ActivityLogRepository;
import com.growthon.gonggwasa.domain.activity.type.Classification;
import com.growthon.gonggwasa.domain.realtime.service.RealtimeHub;
import com.growthon.gonggwasa.domain.realtime.type.RealtimeType;
import com.growthon.gonggwasa.domain.session.dto.BreakResponse;
import com.growthon.gonggwasa.domain.session.dto.CreateSessionRequest;
import com.growthon.gonggwasa.domain.session.dto.SessionResponse;
import com.growthon.gonggwasa.domain.session.dto.UpdateSessionRequest;
import com.growthon.gonggwasa.domain.session.entity.StudyBreak;
import com.growthon.gonggwasa.domain.session.entity.StudySession;
import com.growthon.gonggwasa.domain.session.exception.code.SessionErrorCode;
import com.growthon.gonggwasa.domain.session.repository.StudyBreakRepository;
import com.growthon.gonggwasa.domain.session.repository.StudySessionRepository;
import com.growthon.gonggwasa.domain.session.type.SessionStatus;
import com.growthon.gonggwasa.domain.user.entity.User;
import com.growthon.gonggwasa.domain.user.repository.UserRepository;
import com.growthon.gonggwasa.global.exception.CustomException;
import com.growthon.gonggwasa.global.exception.code.CommonErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudySessionService {
    /** 종료 버튼을 누른 시각을 지키기 위한 상한: 확인 창을 띄워 둔 시간은 이 안에서만 뺀다. */
    private static final long MAX_END_AGO_MS = 60_000;
    /** 시작 시각을 다시 맞출 수 있는 시간: 시작한 지 이 시간 안일 때만 허용한다. */
    private static final long RESTART_WINDOW_SECONDS = 60;

    private final StudySessionRepository sessionRepository;
    private final StudyBreakRepository breakRepository;
    private final ActivityLogRepository activityLogRepository;
    private final UserRepository userRepository;
    private final Clock clock;
    private final RealtimeHub hub;

    @Transactional
    public SessionResponse create(Long userId, CreateSessionRequest request) {
        // 토큰은 유효한데 사용자가 없으면(탈퇴 등) 인증이 필요한 상태로 본다.
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(CommonErrorCode.UNAUTHORIZED));
        if (sessionRepository.findByUserIdAndActiveUserKeyNotNull(userId).isPresent()) {
            throw new CustomException(SessionErrorCode.ACTIVE_SESSION_ALREADY_EXISTS);
        }
        try {
            // active_user_key의 unique 제약이 동시에 들어온 중복 생성을 막는다.
            StudySession session = sessionRepository.saveAndFlush(
                    new StudySession(user, request.goal().strip(), request.studyType(), now()));
            emit(userId, RealtimeType.SESSION_STARTED, session);
            return toResponse(session);
        } catch (DataIntegrityViolationException e) {
            throw new CustomException(SessionErrorCode.ACTIVE_SESSION_ALREADY_EXISTS, e);
        }
    }

    public SessionResponse active(Long userId) {
        return sessionRepository.findByUserIdAndActiveUserKeyNotNull(userId)
                .map(this::toResponse)
                .orElseThrow(() -> new CustomException(SessionErrorCode.SESSION_NOT_FOUND));
    }

    public List<SessionResponse> list(Long userId) {
        List<StudySession> sessions = sessionRepository.findByUserIdOrderByStartedAtDesc(userId);
        // 딴짓·확인 필요 횟수는 세션 전체를 한 번에 집계한다.
        Map<Long, int[]> counts = counts(sessions.stream().map(StudySession::getId).toList());
        return sessions.stream()
                .map(s -> toResponse(s, breakRepository.findBySessionId(s.getId()),
                        counts.getOrDefault(s.getId(), new int[2])))
                .toList();
    }

    public SessionResponse get(Long userId, Long id) {
        return toResponse(owned(userId, id));
    }

    @Transactional
    public SessionResponse pause(Long userId, Long id) {
        StudySession session = owned(userId, id);
        if (session.getStatus() != SessionStatus.RUNNING) {
            throw new CustomException(SessionErrorCode.INVALID_SESSION_STATE);
        }
        Instant now = now();
        breakRepository.save(new StudyBreak(session, now));
        session.markPaused(now);
        emit(userId, RealtimeType.SESSION_PAUSED, session);
        return toResponse(session);
    }

    @Transactional
    public SessionResponse resume(Long userId, Long id) {
        StudySession session = owned(userId, id);
        if (session.getStatus() != SessionStatus.PAUSED) {
            throw new CustomException(SessionErrorCode.INVALID_SESSION_STATE);
        }
        Instant now = now();
        breakRepository.findFirstBySessionIdAndEndedAtIsNull(id).ifPresent(b -> b.end(now));
        session.markResumed(now);
        emit(userId, RealtimeType.SESSION_RESUMED, session);
        return toResponse(session);
    }

    /**
     * 시작한 지 60초 이내이고 휴식이 없는 진행 중 공부의 시작 시각을 지금으로 다시 맞춘다.
     * 휴대폰으로 시작했을 때 노트북 시작 화면이 떠 있던 시간이 타이머에 들어가지 않게 하려는 것이다.
     */
    @Transactional
    public SessionResponse restartClock(Long userId, Long id) {
        StudySession session = owned(userId, id);
        Instant now = now();
        if (session.getStatus() != SessionStatus.RUNNING
                || !breakRepository.findBySessionId(id).isEmpty()
                || session.getStartedAt().isBefore(now.minusSeconds(RESTART_WINDOW_SECONDS))) {
            throw new CustomException(SessionErrorCode.INVALID_SESSION_STATE);
        }
        session.restartAt(now);
        // Helper는 시작 신호를 받자마자 기록을 시작하므로, 새 시작 시각 앞으로 삐져나온 기록은 잘라 낸다.
        for (ActivityLog activity : activityLogRepository.findBySessionIdAndStartedAtBefore(id, now)) {
            if (!activity.getEndedAt().isAfter(now)) {
                activityLogRepository.delete(activity);
            } else {
                activity.trimStart(now, now);
            }
        }
        return toResponse(session);
    }

    /**
     * 종료 확인에 걸린 시간은 최대 60초까지 뺀다.
     * 종료 시각은 세션 시작, 마지막 재개 또는 진행 중인 휴식 시작보다 앞설 수 없다.
     */
    @Transactional
    public SessionResponse complete(Long userId, Long id, Long endedAgoMs) {
        StudySession session = owned(userId, id);
        if (!session.isActive()) {
            throw new CustomException(SessionErrorCode.INVALID_SESSION_STATE);
        }
        Instant now = now();
        List<StudyBreak> breaks = breakRepository.findBySessionId(id);
        Instant endedAt = resolveEndTime(session.getStartedAt(), breaks, now, endedAgoMs);
        for (StudyBreak studyBreak : breaks) {
            if (studyBreak.getEndedAt() == null) {
                studyBreak.end(endedAt);
            }
        }
        // 종료 시각 뒤로 삐져나온 기록(종료 확인 창이 떠 있던 시간)은 잘라 낸다.
        for (ActivityLog activity : activityLogRepository.findBySessionIdAndEndedAtAfter(id, endedAt)) {
            if (!activity.getStartedAt().isBefore(endedAt)) {
                activityLogRepository.delete(activity);
            } else {
                activity.trimEnd(endedAt, now);
            }
        }
        session.markCompleted(endedAt);
        emit(userId, RealtimeType.SESSION_COMPLETED, session);
        return toResponse(session, breaks);
    }

    @Transactional
    public SessionResponse update(Long userId, Long id, UpdateSessionRequest request) {
        StudySession session = owned(userId, id);
        String goal = request.goal() == null ? null : request.goal().strip();
        if (goal != null && goal.isEmpty()) {
            throw new CustomException(CommonErrorCode.INVALID_INPUT_VALUE);
        }
        String memo = request.memo() == null ? null : request.memo().strip();
        session.edit(goal, request.studyType(), memo, now());
        return toResponse(session);
    }

    /** 휴식 구간(시작 순). 진행 중인 휴식은 endedAt이 null이다. */
    public List<BreakResponse> breaksOf(Long userId, Long id) {
        owned(userId, id);
        return breakRepository.findBySessionId(id).stream()
                .sorted(Comparator.comparing(StudyBreak::getStartedAt))
                .map(BreakResponse::from)
                .toList();
    }

    @Transactional
    public void delete(Long userId, Long id) {
        sessionRepository.delete(owned(userId, id));
    }

    // 다른 사용자의 세션은 403이 아니라 404로 응답한다.
    private StudySession owned(Long userId, Long id) {
        return sessionRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new CustomException(SessionErrorCode.SESSION_NOT_FOUND));
    }

    private void emit(Long userId, String type, StudySession session) {
        hub.publish(userId, type, session.getId(), Map.of("status", session.getStatus().name()));
    }

    // MySQL에 저장한 뒤 다시 조회해도 응답 시각이 같도록 마이크로초 단위로 맞춘다.
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private Instant resolveEndTime(Instant startedAt, List<StudyBreak> breaks, Instant now, Long endedAgoMs) {
        long offsetMs = endedAgoMs == null ? 0 : Math.clamp(endedAgoMs, 0L, MAX_END_AGO_MS);
        Instant requestedEnd = now.minusMillis(offsetMs);
        Instant earliestEnd = startedAt;
        for (StudyBreak studyBreak : breaks) {
            Instant boundary = studyBreak.getEndedAt() == null
                    ? studyBreak.getStartedAt() : studyBreak.getEndedAt();
            if (boundary.isAfter(earliestEnd)) {
                earliestEnd = boundary;
            }
        }
        return requestedEnd.isBefore(earliestEnd) ? earliestEnd : requestedEnd;
    }

    private SessionResponse toResponse(StudySession session) {
        return toResponse(session, breakRepository.findBySessionId(session.getId()));
    }

    private SessionResponse toResponse(StudySession session, List<StudyBreak> breaks) {
        int[] counts = counts(List.of(session.getId())).getOrDefault(session.getId(), new int[2]);
        return toResponse(session, breaks, counts);
    }

    private SessionResponse toResponse(StudySession session, List<StudyBreak> breaks, int[] counts) {
        long closedSeconds = 0;
        Instant openStartedAt = null;
        for (StudyBreak b : breaks) {
            if (b.getEndedAt() == null) {
                openStartedAt = b.getStartedAt();
            } else {
                closedSeconds += Duration.between(b.getStartedAt(), b.getEndedAt()).toSeconds();
            }
        }
        return SessionResponse.of(session, closedSeconds, openStartedAt, now(), counts[0], counts[1]);
    }

    /** 세션 id별 [딴짓 후보 횟수, 확인 필요 횟수]. 사용자 수정이 반영된 분류 기준이다. */
    private Map<Long, int[]> counts(List<Long> ids) {
        Map<Long, int[]> result = new HashMap<>();
        if (ids.isEmpty()) {
            return result;
        }
        for (Object[] row : activityLogRepository.countBySessionAndClassification(ids)) {
            int[] c = result.computeIfAbsent((Long) row[0], k -> new int[2]);
            int n = ((Number) row[2]).intValue();
            if (row[1] == Classification.DISTRACTION_CANDIDATE) {
                c[0] = n;
            } else if (row[1] == Classification.UNKNOWN) {
                c[1] = n;
            }
        }
        return result;
    }
}
