package com.growthon.gonggwasa.domain.activity.controller;

import com.growthon.gonggwasa.domain.activity.service.ActivityService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 개인정보 관리: 사용자의 모든 활동(프로그램 사용) 기록을 삭제한다. 공부 세션 자체는 남긴다. */
@RestController
@RequestMapping("/api/activities")
@RequiredArgsConstructor
public class ActivityDataController {
    private final ActivityService service;

    @DeleteMapping
    public Map<String, Integer> deleteAll(@AuthenticationPrincipal Long userId) {
        return Map.of("deleted", service.deleteAll(userId));
    }
}
