package com.growthon.gonggwasa.domain.content.controller;

import com.growthon.gonggwasa.domain.content.dto.ContentJudgementRequest;
import com.growthon.gonggwasa.domain.content.dto.ContentJudgementResponse;
import com.growthon.gonggwasa.domain.content.dto.ProgramJudgementRequest;
import com.growthon.gonggwasa.domain.content.dto.ProgramJudgementResponse;
import com.growthon.gonggwasa.domain.content.service.ContentJudgementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Helper가 규칙만으로 분류하지 못한 프로그램과 사이트를 물어본다. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ContentJudgementController {
    private final ContentJudgementService service;

    @PostMapping("/program-judgements")
    public ProgramJudgementResponse judgeProgram(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody ProgramJudgementRequest request
    ) {
        return service.judgeProgram(userId, request);
    }

    @PostMapping("/content-judgements")
    public ContentJudgementResponse judgeTitle(
            @AuthenticationPrincipal Long userId,
            @Valid @RequestBody ContentJudgementRequest request
    ) {
        return new ContentJudgementResponse(service.judgeTitle(userId, request));
    }
}
