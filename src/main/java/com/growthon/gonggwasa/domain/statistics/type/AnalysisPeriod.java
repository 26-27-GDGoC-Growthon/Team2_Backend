package com.growthon.gonggwasa.domain.statistics.type;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 오늘을 포함한 최근 N일 */
@Getter
@RequiredArgsConstructor
public enum AnalysisPeriod {
    TODAY(1),
    WEEK(7),
    MONTH(30);

    private final int days;
}
