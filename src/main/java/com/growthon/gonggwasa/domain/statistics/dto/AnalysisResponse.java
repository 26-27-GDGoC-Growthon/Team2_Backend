package com.growthon.gonggwasa.domain.statistics.dto;

import com.growthon.gonggwasa.domain.statistics.type.AnalysisPeriod;
import java.time.LocalDate;
import java.util.List;

/** distractionCount는 딴짓 구간 횟수, distractionActivityCount는 개별 딴짓 후보 활동 수(보조 지표)다. */
public record AnalysisResponse(
        AnalysisPeriod period,
        String zone,
        LocalDate from,
        LocalDate to,
        List<Day> days,
        Compared studySeconds,
        Compared distractionCount,
        Compared avgFocusSeconds,
        int completedSessions,
        long avgSessionSeconds,
        List<Bucket> timeOfDay,
        int timeOfDayTotal,
        int timeOfDayWeeks,
        List<AppUsage> apps,
        int appsTotal,
        int distractionActivityCount
) {
    public record Day(LocalDate date, long studySeconds, int distractionCount) {
    }

    /** 이번 기간과 바로 앞의 같은 길이 기간 */
    public record Compared(long current, long previous) {
    }

    public record Bucket(String label, int startHour, int endHour, int count) {
    }

    public record AppUsage(String appName, int count, long seconds) {
    }
}
