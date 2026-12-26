package com.growthon.gonggwasa.domain.activity.service;

import com.growthon.gonggwasa.domain.activity.dto.ApplicationResponse;
import com.growthon.gonggwasa.domain.activity.entity.ActivityLog;
import com.growthon.gonggwasa.domain.activity.repository.ActivityLogRepository;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ApplicationService {
    /** 사용자가 직접 기록한 구간의 appId. 프로그램이 아니므로 목록에서 뺀다. */
    private static final String MANUAL_APP_ID = "manual";

    private final ActivityLogRepository activityRepository;

    /** 지금까지 활동 기록에 나타난 프로그램. 많이 쓴 순서로 돌려준다. */
    public List<ApplicationResponse> list(Long userId) {
        return activityRepository.findByUserSince(userId, Instant.EPOCH).stream()
                .filter(a -> !MANUAL_APP_ID.equals(a.getAppId()))
                .collect(Collectors.groupingBy(ActivityLog::getAppName))
                .values().stream()
                .map(this::toResponse)
                .sorted(Comparator.comparingLong(ApplicationResponse::totalSeconds).reversed()
                        .thenComparing(ApplicationResponse::appName))
                .toList();
    }

    private ApplicationResponse toResponse(List<ActivityLog> logs) {
        ActivityLog first = logs.get(0);
        Instant firstSeen = logs.stream().map(ActivityLog::getStartedAt).min(Comparator.naturalOrder()).orElseThrow();
        Instant lastSeen = logs.stream().map(ActivityLog::getEndedAt).max(Comparator.naturalOrder()).orElseThrow();
        long seconds = logs.stream().mapToLong(ActivityLog::durationSeconds).sum();
        return new ApplicationResponse(first.getAppId(), first.getAppName(), firstSeen, lastSeen, logs.size(), seconds);
    }
}
