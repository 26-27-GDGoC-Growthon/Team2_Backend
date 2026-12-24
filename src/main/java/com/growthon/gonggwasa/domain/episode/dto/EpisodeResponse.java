package com.growthon.gonggwasa.domain.episode.dto;

import com.growthon.gonggwasa.domain.episode.type.EpisodeStatus;
import java.time.Instant;
import java.util.List;

/**
 * totalDistractionCandidateSeconds: 실제 딴짓 후보 시간(중간의 공부 시간은 제외).
 * rangeSeconds: 흐름의 시간 범위(처음 딴짓 시작 ~ 마지막 딴짓 종료).
 */
public record EpisodeResponse(
        Long id,
        Long sessionId,
        String key,
        EpisodeStatus status,
        Instant startedAt,
        Instant endedAt,
        Instant lastDistractionEndedAt,
        Instant firstAlertedAt,
        Instant lastAlertedAt,
        long totalDistractionCandidateSeconds,
        long rangeSeconds,
        int distractionActivityCount,
        List<EpisodeActivityResponse> activities
) {
}
