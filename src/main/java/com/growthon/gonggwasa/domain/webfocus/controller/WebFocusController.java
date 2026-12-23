package com.growthon.gonggwasa.domain.webfocus.controller;

import com.growthon.gonggwasa.domain.webfocus.dto.WebFocusResponse;
import com.growthon.gonggwasa.domain.webfocus.service.WebFocusService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/web-focus")
@RequiredArgsConstructor
public class WebFocusController {
    private final WebFocusService webFocusService;

    @PostMapping
    public ResponseEntity<Void> enter(@AuthenticationPrincipal Long userId) {
        webFocusService.enter(userId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> leave(@AuthenticationPrincipal Long userId) {
        webFocusService.leave(userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<WebFocusResponse> status(@AuthenticationPrincipal Long userId) {
        return ResponseEntity.ok(webFocusService.status(userId));
    }
}
