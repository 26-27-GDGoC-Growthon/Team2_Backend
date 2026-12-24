package com.growthon.gonggwasa.domain.statistics.dto;

import java.time.LocalDate;

public record StatisticsRange(LocalDate from, LocalDate to, String zone) {
}
