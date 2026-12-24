package com.growthon.gonggwasa.domain.episode.controller;

import com.growthon.gonggwasa.domain.episode.dto.EpisodeResponse;
import com.growthon.gonggwasa.domain.episode.dto.EpisodeStateRequest;
import com.growthon.gonggwasa.domain.episode.service.EpisodeService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/study-sessions/{sessionId}/distraction-episodes")
@RequiredArgsConstructor
public class EpisodeController {
    private final EpisodeService service;

    @GetMapping
    public List<EpisodeResponse> list(@AuthenticationPrincipal Long userId, @PathVariable Long sessionId) {
        return service.list(userId, sessionId);
    }

    @GetMapping("/{episodeId}")
    public EpisodeResponse get(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long sessionId,
            @PathVariable Long episodeId
    ) {
        return service.get(userId, sessionId, episodeId);
    }

    /** (Helper) 흐름 키로 상태를 저장한다. */
    @PutMapping("/by-key/{key}")
    public EpisodeResponse put(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long sessionId,
            @PathVariable @NotBlank @Size(max = 64) String key,
            @RequestBody EpisodeStateRequest request
    ) {
        return service.upsertState(userId, sessionId, key, request);
    }
}
