package com.growthon.gonggwasa.domain.session.service;

import com.growthon.gonggwasa.domain.session.repository.StudySessionRepository;
import com.growthon.gonggwasa.domain.settings.entity.NotificationSettings;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 사용자가 정한 보관 기간이 지난, 끝난 공부 기록을 매일 삭제한다. 진행 중인 세션과 "계속 보관" 사용자는 건드리지 않는다. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RetentionPurger {
    private final StudySessionRepository sessionRepository;
    private final Clock clock;

    @Scheduled(cron = "${app.retention.cron:0 30 3 * * *}", zone = "UTC")
    @Transactional
    public void purge() {
        Instant now = clock.instant();
        int deleted = 0;
        for (int months : NotificationSettings.RETENTION_CHOICES) {
            if (months == 0) {
                continue;
            }
            Instant cutoff = now.atZone(ZoneOffset.UTC).minusMonths(months).toInstant();
            deleted += sessionRepository.purgeEndedBefore(cutoff, months);
        }
        if (deleted > 0) {
            log.info("보관 기간이 지난 공부 세션 {}개를 삭제했습니다.", deleted);
        }
    }
}
