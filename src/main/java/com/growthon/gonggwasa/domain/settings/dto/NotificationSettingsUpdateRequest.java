package com.growthon.gonggwasa.domain.settings.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record NotificationSettingsUpdateRequest(
        Boolean enabled,
        @Min(10) @Max(3600) Integer firstAlertSeconds,
        @Min(60) @Max(86400) Integer repeatAlertSeconds,
        Integer retentionMonths,
        Boolean contentCheckConsent,
        Boolean programCheckConsent
) {
}
