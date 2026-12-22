package com.growthon.gonggwasa.domain.settings.controller;

import com.growthon.gonggwasa.domain.settings.dto.NotificationSettingsResponse;
import com.growthon.gonggwasa.domain.settings.dto.NotificationSettingsUpdateRequest;
import com.growthon.gonggwasa.domain.settings.service.NotificationSettingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/settings/notifications")
@RequiredArgsConstructor
public class NotificationSettingsController {
    private final NotificationSettingsService notificationSettingsService;

    @GetMapping
    public ResponseEntity<NotificationSettingsResponse> get(@AuthenticationPrincipal Long userId) {
        return ResponseEntity.ok(notificationSettingsService.get(userId));
    }

    @PatchMapping
    public ResponseEntity<NotificationSettingsResponse> update(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody NotificationSettingsUpdateRequest request
    ) {
        return ResponseEntity.ok(notificationSettingsService.update(userId, request));
    }
}
