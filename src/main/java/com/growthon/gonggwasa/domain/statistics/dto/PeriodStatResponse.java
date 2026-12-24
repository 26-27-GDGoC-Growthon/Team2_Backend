package com.growthon.gonggwasa.domain.statistics.dto;

import java.time.LocalDate;

public record PeriodStatResponse(
        LocalDate start,
        LocalDate end,
        int sessionCount,
        long studySeconds,
        int distractionCount
) {
}
