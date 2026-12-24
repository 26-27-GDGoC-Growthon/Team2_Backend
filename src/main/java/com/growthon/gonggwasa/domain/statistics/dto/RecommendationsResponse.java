package com.growthon.gonggwasa.domain.statistics.dto;

import java.util.List;

public record RecommendationsResponse(
        StatisticsRange range,
        boolean enoughData,
        String notice,
        List<Recommendation> items
) {
    public record Recommendation(String id, String title, String message, String evidence) {
    }
}
