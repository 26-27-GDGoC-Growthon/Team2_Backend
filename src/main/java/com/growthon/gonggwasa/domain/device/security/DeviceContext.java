package com.growthon.gonggwasa.domain.device.security;

import org.springframework.security.core.Authentication;

/** 기기 토큰으로 인증된 요청에서 어느 기기인지 꺼낸다. 사용자 JWT 요청이면 null. */
public final class DeviceContext {
    public record Details(Long deviceId) {}

    private DeviceContext() {}

    public static Long deviceId(Authentication auth) {
        return auth != null && auth.getDetails() instanceof Details d ? d.deviceId() : null;
    }
}
