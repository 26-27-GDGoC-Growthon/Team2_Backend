package com.growthon.gonggwasa.domain.realtime.controller;

import com.growthon.gonggwasa.domain.device.security.DeviceContext;
import com.growthon.gonggwasa.domain.device.security.DeviceTokenFilter;
import com.growthon.gonggwasa.domain.realtime.service.RealtimeHub;
import com.growthon.gonggwasa.domain.realtime.service.RealtimeHub.Kind;
import com.growthon.gonggwasa.domain.realtime.service.RealtimeHub.PollResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.async.DeferredResult;

/**
 * 실시간 알림(롱 폴링). 웹은 사용자 토큰, PC Helper와 휴대폰은 기기 토큰으로 호출한다. 사용자는 자기 이벤트만 받는다.
 * 처음에는 since 없이 부르고, 그 뒤에는 직전 응답의 version을 since로 보내 새 이벤트를 기다린다.
 * 변경은 이벤트가 아니라 REST로만 한다. 이 API는 "바뀌었으니 다시 조회하라"는 알림이다.
 */
@RestController
@RequiredArgsConstructor
public class RealtimeController {
    private final RealtimeHub hub;

    @GetMapping("/api/realtime/events")
    public DeferredResult<PollResponse> events(Authentication auth, @RequestParam(required = false) Long since) {
        Long userId = (Long) auth.getPrincipal();
        boolean phone = auth.getAuthorities().stream().anyMatch(a -> DeviceTokenFilter.PHONE_AUTHORITY.equals(a.getAuthority()));
        boolean helper = auth.getAuthorities().stream().anyMatch(a -> DeviceTokenFilter.AUTHORITY.equals(a.getAuthority()));
        Kind kind = phone ? Kind.PHONE : helper ? Kind.HELPER : Kind.USER;
        return hub.poll(userId, kind, DeviceContext.deviceId(auth), since);
    }
}
