package com.growthon.gonggwasa.domain.session.controller;

import com.growthon.gonggwasa.domain.session.dto.BreakResponse;
import com.growthon.gonggwasa.domain.session.dto.CompleteSessionRequest;
import com.growthon.gonggwasa.domain.session.dto.CreateSessionRequest;
import com.growthon.gonggwasa.domain.session.dto.SessionResponse;
import com.growthon.gonggwasa.domain.session.dto.UpdateSessionRequest;
import com.growthon.gonggwasa.domain.session.service.StudySessionService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/study-sessions")
@RequiredArgsConstructor
public class StudySessionController {
    private final StudySessionService service;

    @PostMapping
    public ResponseEntity<SessionResponse> create(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody CreateSessionRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(userId, request));
    }

    @GetMapping("/active")
    public SessionResponse active(@AuthenticationPrincipal Long userId) {
        return service.active(userId);
    }

    @GetMapping
    public List<SessionResponse> list(@AuthenticationPrincipal Long userId) {
        return service.list(userId);
    }

    @GetMapping("/{id}")
    public SessionResponse get(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return service.get(userId, id);
    }

    @PatchMapping("/{id}")
    public SessionResponse update(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long id,
            @Valid @RequestBody UpdateSessionRequest request
    ) {
        return service.update(userId, id, request);
    }

    @GetMapping("/{id}/breaks")
    public List<BreakResponse> breaks(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return service.breaksOf(userId, id);
    }

    @PostMapping("/{id}/pause")
    public SessionResponse pause(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return service.pause(userId, id);
    }

    @PostMapping("/{id}/resume")
    public SessionResponse resume(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return service.resume(userId, id);
    }

    @PostMapping("/{id}/restart-clock")
    public SessionResponse restartClock(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return service.restartClock(userId, id);
    }

    @PostMapping("/{id}/complete")
    public SessionResponse complete(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long id,
            @RequestBody(required = false) CompleteSessionRequest request
    ) {
        return service.complete(userId, id, request == null ? null : request.endedAgoMs());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Long userId, @PathVariable Long id) {
        service.delete(userId, id);
        return ResponseEntity.noContent().build();
    }
}
