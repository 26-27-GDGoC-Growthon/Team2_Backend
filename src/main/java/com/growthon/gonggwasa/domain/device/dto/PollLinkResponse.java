package com.growthon.gonggwasa.domain.device.dto;

/** status: PENDING | APPROVED | DENIED | EXPIRED. APPROVED일 때만 토큰이 들어 있다(한 번만). */
public record PollLinkResponse(String status, Long deviceId, String deviceToken, String nickname) {
    public static PollLinkResponse of(String status) {
        return new PollLinkResponse(status, null, null, null);
    }
}
