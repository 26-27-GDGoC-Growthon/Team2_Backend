package com.growthon.gonggwasa.domain.settings.dto;

import com.growthon.gonggwasa.domain.settings.entity.NotificationSettings;
import java.time.Instant;

public record NotificationSettingsResponse(
        boolean enabled,
        int firstAlertSeconds,
        int repeatAlertSeconds,
        int retentionMonths,
        boolean contentCheckConsent,
        Instant contentCheckConsentAt,
        boolean programCheckConsent,
        Instant programCheckConsentAt,
        boolean consentPending
) {
    public static NotificationSettingsResponse from(NotificationSettings s) {
        return new NotificationSettingsResponse(
                s.isEnabled(),
                s.getFirstAlertSeconds(),
                s.getRepeatAlertSeconds(),
                s.getRetentionMonths(),
                s.isContentCheckConsent(),
                s.getContentCheckConsentAt(),
                s.isProgramCheckConsent(),
                s.getProgramCheckConsentAt(),
                s.isConsentPending()
        );
    }

    /** 아직 설정을 바꾼 적 없는 사용자에게 돌려주는 기본값. */
    public static NotificationSettingsResponse defaults() {
        return new NotificationSettingsResponse(
                NotificationSettings.DEFAULT_ENABLED,
                NotificationSettings.DEFAULT_FIRST_ALERT_SECONDS,
                NotificationSettings.DEFAULT_REPEAT_ALERT_SECONDS,
                NotificationSettings.DEFAULT_RETENTION_MONTHS,
                false, null,
                false, null,
                false
        );
    }
}
