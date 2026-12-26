package com.growthon.gonggwasa.domain.statistics.dto;

import java.util.List;

public record TimeDistributionResponse(StatisticsRange range, List<HourStat> hours, int minStudySecondsForRate) {
    /** distractionsPerStudyHour는 공부 시간이 너무 적으면 null이다. */
    public record HourStat(int hour, long studySeconds, int distractionCount, Double distractionsPerStudyHour) {
    }
}
