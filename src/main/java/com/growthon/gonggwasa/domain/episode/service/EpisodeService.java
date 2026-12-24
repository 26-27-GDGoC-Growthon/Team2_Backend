package com.growthon.gonggwasa.domain.episode.service;

import com.growthon.gonggwasa.domain.activity.entity.ActivityLog;
import com.growthon.gonggwasa.domain.activity.repository.ActivityLogRepository;
import com.growthon.gonggwasa.domain.activity.type.Classification;
import com.growthon.gonggwasa.domain.episode.dto.EpisodeActivityResponse;
import com.growthon.gonggwasa.domain.episode.dto.EpisodeResponse;
import com.growthon.gonggwasa.domain.episode.dto.EpisodeStateRequest;
import com.growthon.gonggwasa.domain.episode.entity.DistractionEpisode;
import com.growthon.gonggwasa.domain.episode.exception.code.EpisodeErrorCode;
import com.growthon.gonggwasa.domain.episode.repository.DistractionEpisodeRepository;
import com.growthon.gonggwasa.domain.realtime.service.RealtimeHub;
import com.growthon.gonggwasa.domain.realtime.type.RealtimeType;
import com.growthon.gonggwasa.domain.session.exception.code.SessionErrorCode;
import com.growthon.gonggwasa.domain.session.repository.StudySessionRepository;
import com.growthon.gonggwasa.global.exception.CustomException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 딴짓 흐름. 시간·횟수는 연결된 활동에서 매번 계산하고(저장하지 않아 어긋나지 않는다), 알림 시각·상태만 저장한다.
 * 사용자가 고친 활동 분류는 그대로 반영된다(자동 분류가 덮어쓰지 않는다).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EpisodeService {
    private final DistractionEpisodeRepository repo;
    private final ActivityLogRepository activities;
    private final StudySessionRepository sessions;
    private final RealtimeHub hub;
    private final Clock clock;

    /**
     * 딴짓 후보 활동의 "개별 활동 수". Helper는 활동을 15초 단위로 끊어 보내므로, 같은 세션·같은 프로그램의 이어지는
     * 기록(간격 5초 이하)은 프로그램 사용 구간 하나로 센다. 입력은 시작 시각 순이어야 한다.
     */
    public static int countRuns(List<ActivityLog> sortedByStart) {
        Map<String, ActivityLog> last = new HashMap<>();
        int n = 0;
        for (ActivityLog a : sortedByStart) {
            if (a.getEffectiveClassification() != Classification.DISTRACTION_CANDIDATE) continue;
            String key = a.getSession().getId() + "|" + a.getAppName();
            ActivityLog prev = last.get(key);
            if (prev == null || Duration.between(prev.getEndedAt(), a.getStartedAt()).toSeconds() > 5) n++;
            last.put(key, a);
        }
        return n;
    }

    private DistractionEpisode findOrCreate(Long sessionId, String key) {
        return repo.findBySessionIdAndClientKey(sessionId, key)
                .orElseGet(() -> repo.saveAndFlush(new DistractionEpisode(sessionId, key, clock.instant())));
    }

    /** 딴짓 후보 활동을 흐름에 연결한다(흐름이 없으면 만든다). 같은 키는 하나의 흐름이다. */
    @Transactional
    public void link(Long sessionId, String key, ActivityLog log) {
        if (key == null || key.isBlank() || log.getEffectiveClassification() != Classification.DISTRACTION_CANDIDATE) return;
        log.linkEpisode(findOrCreate(sessionId, key).getId());
    }

    /** Helper가 보낸 흐름 상태를 저장한다(없으면 만든다). */
    @Transactional
    public EpisodeResponse upsertState(Long userId, Long sessionId, String key, EpisodeStateRequest request) {
        requireOwned(userId, sessionId);
        DistractionEpisode episode = findOrCreate(sessionId, key);
        episode.applyState(request.status(), request.firstAlertedAt(), request.lastAlertedAt(), clock.instant());
        hub.publish(userId, RealtimeType.ACTIVITY_UPDATED, sessionId, Map.of("episodeId", episode.getId()));
        return toResponse(episode, activities.findBySessionIdOrderByStartedAtAsc(sessionId));
    }

    public List<EpisodeResponse> list(Long userId, Long sessionId) {
        requireOwned(userId, sessionId);
        List<ActivityLog> logs = activities.findBySessionIdOrderByStartedAtAsc(sessionId);
        return repo.findBySessionIdOrderByIdAsc(sessionId).stream().map(e -> toResponse(e, logs)).toList();
    }

    public EpisodeResponse get(Long userId, Long sessionId, Long episodeId) {
        return list(userId, sessionId).stream().filter(e -> e.id().equals(episodeId)).findFirst()
                .orElseThrow(() -> new CustomException(EpisodeErrorCode.EPISODE_NOT_FOUND));
    }

    // 다른 사용자의 세션은 403이 아니라 404로 응답한다.
    private void requireOwned(Long userId, Long sessionId) {
        if (sessions.findByIdAndUserId(sessionId, userId).isEmpty()) {
            throw new CustomException(SessionErrorCode.SESSION_NOT_FOUND);
        }
    }

    private EpisodeResponse toResponse(DistractionEpisode e, List<ActivityLog> all) {
        List<ActivityLog> linked = all.stream().filter(a -> e.getId().equals(a.getEpisodeId())).toList();
        List<ActivityLog> candidates = linked.stream()
                .filter(a -> a.getEffectiveClassification() == Classification.DISTRACTION_CANDIDATE).toList();
        Instant start = linked.stream().map(ActivityLog::getStartedAt).min(Comparator.naturalOrder()).orElse(null);
        Instant end = linked.stream().map(ActivityLog::getEndedAt).max(Comparator.naturalOrder()).orElse(null);
        long total = candidates.stream().mapToLong(ActivityLog::durationSeconds).sum();
        long range = start == null ? 0 : Duration.between(start, end).toSeconds();
        return new EpisodeResponse(e.getId(), e.getSessionId(), e.getClientKey(), e.getStatus(),
                start, end, end, e.getFirstAlertedAt(), e.getLastAlertedAt(),
                total, range, countRuns(candidates), linked.stream().map(EpisodeActivityResponse::from).toList());
    }
}
