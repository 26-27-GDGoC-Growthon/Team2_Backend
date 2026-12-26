package com.growthon.gonggwasa.domain.statistics.dto;

import java.time.LocalDate;

public record DayStatResponse(LocalDate date, int sessionCount, long studySeconds, int distractionCount) {
}
