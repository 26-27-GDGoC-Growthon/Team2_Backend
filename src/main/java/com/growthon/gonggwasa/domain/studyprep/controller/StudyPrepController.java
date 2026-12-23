package com.growthon.gonggwasa.domain.studyprep.controller;

import com.growthon.gonggwasa.domain.studyprep.dto.StudyPrepResponse;
import com.growthon.gonggwasa.domain.studyprep.service.StudyPrepService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/study-prep")
@RequiredArgsConstructor
public class StudyPrepController {
    private final StudyPrepService studyPrepService;

    @PostMapping
    public ResponseEntity<Void> enter(
            @AuthenticationPrincipal Long userId,
            @RequestParam(defaultValue = "false") boolean flip
    ) {
        studyPrepService.enter(userId, flip);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> leave(@AuthenticationPrincipal Long userId) {
        studyPrepService.leave(userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<StudyPrepResponse> status(@AuthenticationPrincipal Long userId) {
        return ResponseEntity.ok(studyPrepService.status(userId));
    }
}
