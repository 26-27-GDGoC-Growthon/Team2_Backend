package com.growthon.gonggwasa.domain.statistics.dto;

public record AppStatResponse(
        String appName,
        int count,
        long seconds,
        long studySeconds,
        long distractionSeconds,
        long unknownSeconds
) {
}
