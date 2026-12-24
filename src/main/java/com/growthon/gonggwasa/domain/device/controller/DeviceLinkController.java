package com.growthon.gonggwasa.domain.device.controller;

import com.growthon.gonggwasa.domain.device.dto.CreateLinkRequest;
import com.growthon.gonggwasa.domain.device.dto.CreateLinkResponse;
import com.growthon.gonggwasa.domain.device.dto.LinkInfoResponse;
import com.growthon.gonggwasa.domain.device.dto.PollLinkRequest;
import com.growthon.gonggwasa.domain.device.dto.PollLinkResponse;
import com.growthon.gonggwasa.domain.device.service.DeviceLinkService;
import jakarta.servlet.http.HttpServletRequest;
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
@RequestMapping("/api/device-links")
@RequiredArgsConstructor
public class DeviceLinkController {
    private final DeviceLinkService deviceLinkService;

    /** (Helper, 인증 없음) 연결 요청 만들기 */
    @PostMapping
    public ResponseEntity<CreateLinkResponse> create(
            @Valid @RequestBody CreateLinkRequest request,
            HttpServletRequest http
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(deviceLinkService.create(http.getRemoteAddr(), request));
    }

    /** (사용자) 승인 화면에 보여 줄 요청 정보 */
    @GetMapping("/{requestId}")
    public ResponseEntity<LinkInfoResponse> info(@PathVariable String requestId) {
        return ResponseEntity.ok(deviceLinkService.info(requestId));
    }

    @PostMapping("/{requestId}/approve")
    public ResponseEntity<Void> approve(@PathVariable String requestId, @AuthenticationPrincipal Long userId) {
        deviceLinkService.approve(requestId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{requestId}/deny")
    public ResponseEntity<Void> deny(@PathVariable String requestId) {
        deviceLinkService.deny(requestId);
        return ResponseEntity.noContent().build();
    }

    /** (Helper, 인증 없음) 승인 여부 확인 */
    @PostMapping("/{requestId}/poll")
    public ResponseEntity<PollLinkResponse> poll(
            @PathVariable String requestId,
            @Valid @RequestBody PollLinkRequest request
    ) {
        return ResponseEntity.ok(deviceLinkService.poll(requestId, request.pollToken()));
    }
}
