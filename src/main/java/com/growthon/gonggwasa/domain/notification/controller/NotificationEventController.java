package com.growthon.gonggwasa.domain.notification.controller;

import com.growthon.gonggwasa.domain.notification.dto.NotificationListResponse;
import com.growthon.gonggwasa.domain.notification.dto.NotificationRequest;
import com.growthon.gonggwasa.domain.notification.dto.NotificationResponse;
import com.growthon.gonggwasa.domain.notification.service.NotificationEventService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/study-sessions/{sessionId}/notifications")
@RequiredArgsConstructor
public class NotificationEventController {
    private final NotificationEventService service;

    /** (Helper·사용자) 알림 발생 기록. 새로 저장하면 201, 이미 받은 이벤트면 200 */
    @PostMapping
    public ResponseEntity<NotificationResponse> create(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long sessionId,
            @Valid @RequestBody NotificationRequest request
    ) {
        var saved = service.record(userId, sessionId, request);
        return ResponseEntity.status(saved.created() ? HttpStatus.CREATED : HttpStatus.OK).body(saved.notification());
    }

    @GetMapping
    public NotificationListResponse list(@AuthenticationPrincipal Long userId, @PathVariable Long sessionId) {
        return service.list(userId, sessionId);
    }
}
