package com.growthon.gonggwasa.domain.auth.dto;

/** mailEnabled: 재설정 메일을 보낼 수 있는 서버인지 */
public record RecoveryOptionsResponse(boolean mailEnabled) {
}
