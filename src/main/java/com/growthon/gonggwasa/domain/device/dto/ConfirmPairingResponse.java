package com.growthon.gonggwasa.domain.device.dto;

/** deviceToken은 이 응답에서만 볼 수 있다. */
public record ConfirmPairingResponse(Long deviceId, String deviceToken, String nickname) {
}
