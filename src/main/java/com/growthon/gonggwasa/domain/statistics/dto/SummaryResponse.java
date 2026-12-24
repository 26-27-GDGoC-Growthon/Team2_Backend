package com.growthon.gonggwasa.domain.statistics.dto;

/** distractionCount는 딴짓 구간 횟수, distractionActivityCount는 개별 딴짓 후보 활동 수(보조 지표)다. */
public record SummaryResponse(
        StatisticsRange range,
        int sessionCount,
        long totalSessionSeconds,
        long estimatedStudySeconds,
        long confirmedStudySeconds,
        long distractionCandidateSeconds,
        long confirmedDistractionSeconds,
        long unknownSeconds,
        long breakSeconds,
        int distractionCount,
        FirstDistraction firstDistraction,
        int distractionActivityCount
) {
    /** averageSeconds: 딴짓이 있던 세션의 첫 딴짓까지 평균 시간. 딴짓이 한 번도 없으면 null */
    public record FirstDistraction(Long averageSeconds, int sessionsWithDistraction, int sessionsWithoutDistraction) {
    }
}
