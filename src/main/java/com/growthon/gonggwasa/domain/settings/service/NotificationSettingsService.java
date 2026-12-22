package com.growthon.gonggwasa.domain.settings.service;

import com.growthon.gonggwasa.domain.realtime.service.RealtimeHub;
import com.growthon.gonggwasa.domain.realtime.type.RealtimeType;
import com.growthon.gonggwasa.domain.settings.dto.NotificationSettingsResponse;
import com.growthon.gonggwasa.domain.settings.dto.NotificationSettingsUpdateRequest;
import com.growthon.gonggwasa.domain.settings.entity.NotificationSettings;
import com.growthon.gonggwasa.domain.settings.repository.NotificationSettingsRepository;
import com.growthon.gonggwasa.global.exception.CustomException;
import com.growthon.gonggwasa.global.exception.code.CommonErrorCode;
import java.time.Clock;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** 딴짓 알림 설정. 행이 없으면 기본값을 돌려주고, 처음 수정할 때 만든다. */
@Service
@RequiredArgsConstructor
public class NotificationSettingsService {
    private final NotificationSettingsRepository repo;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final RealtimeHub hub;

    public NotificationSettingsResponse get(Long userId) {
        return repo.findByUserId(userId)
                .map(NotificationSettingsResponse::from)
                .orElseGet(NotificationSettingsResponse::defaults);
    }

    public NotificationSettingsResponse update(Long userId, NotificationSettingsUpdateRequest req) {
        if (req.retentionMonths() != null && !NotificationSettings.RETENTION_CHOICES.contains(req.retentionMonths())) {
            throw new CustomException(CommonErrorCode.INVALID_INPUT_VALUE);
        }
        try {
            return apply(userId, req);
        } catch (DataIntegrityViolationException e) {
            // 같은 사용자의 첫 수정이 동시에 들어와 user_id 유니크 제약에 걸린 경우: 이미 만들어졌으니 한 번 더 반영한다.
            return apply(userId, req);
        }
    }

    private NotificationSettingsResponse apply(Long userId, NotificationSettingsUpdateRequest req) {
        return tx.execute(status -> {
            NotificationSettings s = repo.findByUserId(userId).orElseGet(() -> new NotificationSettings(userId, clock.instant()));
            s.update(req.enabled(), req.firstAlertSeconds(), req.repeatAlertSeconds(), req.retentionMonths(), clock.instant());
            if (req.contentCheckConsent() != null) s.changeContentCheckConsent(req.contentCheckConsent(), clock.instant());
            if (req.programCheckConsent() != null) s.changeProgramCheckConsent(req.programCheckConsent(), clock.instant());
            s.normalizeConsent(clock.instant());
            // 동의 화면에 답했다(동의하든 안 하든): 소셜 가입 직후의 동의 화면은 다시 뜨지 않는다.
            if (req.programCheckConsent() != null || req.contentCheckConsent() != null) s.answerConsent(clock.instant());
            NotificationSettingsResponse r = NotificationSettingsResponse.from(repo.saveAndFlush(s));
            hub.publish(userId, RealtimeType.NOTIFICATION_SETTINGS_UPDATED, null, Map.of());
            return r;
        });
    }
}
