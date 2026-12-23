package com.growthon.gonggwasa.domain.session.service;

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
import java.util.Comparator;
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
public class StudySessionService {
    /** 종료 버튼을 누른 시각을 지키기 위한 상한: 확인 창을 띄워 둔 시간은 이 안에서만 뺀다. */
    private static final long MAX_END_AGO_MS = 60_000;
    /** 시작 시각을 다시 맞출 수 있는 시간: 시작한 지 이 시간 안일 때만 허용한다. */
    private static final long RESTART_WINDOW_SECONDS = 60;

    private final StudySessionRepository sessionRepository;
    private final StudyBreakRepository breakRepository;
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
                    new StudySession(user, request.goal().strip(), request.studyType(), clock.instant()));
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
        return sessionRepository.findByUserIdOrderByStartedAtDesc(userId).stream()
                .map(this::toResponse)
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
        Instant now = clock.instant();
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
        Instant now = clock.instant();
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
        Instant now = clock.instant();
        if (session.getStatus() != SessionStatus.RUNNING
                || !breakRepository.findBySessionId(id).isEmpty()
                || session.getStartedAt().isBefore(now.minusSeconds(RESTART_WINDOW_SECONDS))) {
            throw new CustomException(SessionErrorCode.INVALID_SESSION_STATE);
        }
        session.restartAt(now);
        return toResponse(session);
    }

    /**
     * 공부를 끝낸다. endedAgoMs가 있으면 종료 버튼을 누른 때가 지금보다 그만큼 전이라고 보고 그 시각을 끝으로 삼는다.
     * 시작 시각(진행 중인 휴식이 있으면 그 시작 시각)보다 앞설 수 없고 60초를 넘길 수 없다.
     */
    @Transactional
    public SessionResponse complete(Long userId, Long id, Long endedAgoMs) {
        StudySession session = owned(userId, id);
        if (!session.isActive()) {
            throw new CustomException(SessionErrorCode.INVALID_SESSION_STATE);
        }
        Instant now = clock.instant();
        Optional<StudyBreak> openBreak = breakRepository.findFirstBySessionIdAndEndedAtIsNull(id);
        Instant end = now;
        if (endedAgoMs != null && endedAgoMs > 0) {
            end = now.minusMillis(Math.min(endedAgoMs, MAX_END_AGO_MS));
            if (end.isBefore(session.getStartedAt())) {
                end = session.getStartedAt();
            }
            if (openBreak.isPresent() && end.isBefore(openBreak.get().getStartedAt())) {
                end = openBreak.get().getStartedAt();
            }
        }
        final Instant endedAt = end;
        openBreak.ifPresent(b -> b.end(endedAt));
        session.markCompleted(endedAt);
        emit(userId, RealtimeType.SESSION_COMPLETED, session);
        return toResponse(session);
    }

    @Transactional
    public SessionResponse update(Long userId, Long id, UpdateSessionRequest request) {
        StudySession session = owned(userId, id);
        String goal = request.goal() == null ? null : request.goal().strip();
        if (goal != null && goal.isEmpty()) {
            throw new CustomException(CommonErrorCode.INVALID_INPUT_VALUE);
        }
        String memo = request.memo() == null ? null : request.memo().strip();
        session.edit(goal, request.studyType(), memo, clock.instant());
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

    private SessionResponse toResponse(StudySession session) {
        long closedSeconds = 0;
        Instant openStartedAt = null;
        for (StudyBreak b : breakRepository.findBySessionId(session.getId())) {
            if (b.getEndedAt() == null) {
                openStartedAt = b.getStartedAt();
            } else {
                closedSeconds += Duration.between(b.getStartedAt(), b.getEndedAt()).toSeconds();
            }
        }
        return SessionResponse.of(session, closedSeconds, openStartedAt, clock.instant());
    }
}

