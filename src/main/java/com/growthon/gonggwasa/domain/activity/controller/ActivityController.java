package com.growthon.gonggwasa.domain.activity.controller;

import com.growthon.gonggwasa.domain.activity.dto.ActivityResponse;
import com.growthon.gonggwasa.domain.activity.dto.BatchActivityRequest;
import com.growthon.gonggwasa.domain.activity.dto.CreateActivityRequest;
import com.growthon.gonggwasa.domain.activity.dto.UpdateActivityRequest;
import com.growthon.gonggwasa.domain.activity.service.ActivityService;
import com.growthon.gonggwasa.domain.device.security.DeviceContext;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/study-sessions/{sessionId}/activities")
@RequiredArgsConstructor
public class ActivityController {
    private final ActivityService service;

    /** 새로 저장하면 201, 이미 받은 이벤트를 다시 보낸 것이면 200과 기존 기록을 돌려준다. */
    @PostMapping
    public ResponseEntity<ActivityResponse> create(
            @AuthenticationPrincipal Long userId,
            Authentication auth,
            @PathVariable Long sessionId,
            @Valid @RequestBody CreateActivityRequest request
    ) {
        var saved = service.record(userId, sessionId, DeviceContext.deviceId(auth), request);
        HttpStatus status = saved.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(ActivityResponse.from(saved.log()));
    }

    /** 기록마다 따로 저장한다. 중간에 실패하면 앞의 기록은 남으므로 같은 요청을 그대로 다시 보내면 된다. */
    @PostMapping("/batch")
    public List<ActivityResponse> batch(
            @AuthenticationPrincipal Long userId,
            Authentication auth,
            @PathVariable Long sessionId,
            @Valid @RequestBody BatchActivityRequest request
    ) {
        Long deviceId = DeviceContext.deviceId(auth);
        return request.activities().stream()
                .map(a -> ActivityResponse.from(service.record(userId, sessionId, deviceId, a).log()))
                .toList();
    }

    @GetMapping
    public List<ActivityResponse> list(@AuthenticationPrincipal Long userId, @PathVariable Long sessionId) {
        return service.list(userId, sessionId).stream().map(ActivityResponse::from).toList();
    }

    @PatchMapping("/{id}")
    public ActivityResponse update(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long sessionId,
            @PathVariable Long id,
            @Valid @RequestBody UpdateActivityRequest request
    ) {
        return ActivityResponse.from(service.edit(userId, sessionId, id, request));
    }
}
