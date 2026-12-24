package com.growthon.gonggwasa.domain.activity.controller;

import com.growthon.gonggwasa.domain.activity.dto.ApplicationResponse;
import com.growthon.gonggwasa.domain.activity.service.ApplicationService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/applications")
@RequiredArgsConstructor
public class ApplicationController {
    private final ApplicationService service;

    @GetMapping
    public List<ApplicationResponse> list(@AuthenticationPrincipal Long userId) {
        return service.list(userId);
    }
}
