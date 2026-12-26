package com.growthon.gonggwasa.domain.auth.exception.code;

import com.growthon.gonggwasa.global.exception.code.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum AuthErrorCode implements ErrorCode {
    INVALID_CREDENTIALS("AUTH_001", HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."),
    INVALID_TOKEN("AUTH_002", HttpStatus.UNAUTHORIZED, "유효하지 않은 토큰입니다."),
    TOO_MANY_LOGIN_ATTEMPTS("AUTH_003", HttpStatus.TOO_MANY_REQUESTS, "로그인 시도 횟수를 초과했습니다. 잠시 후 다시 시도해 주세요."),
    RESET_LINK_INVALID("AUTH_004", HttpStatus.BAD_REQUEST, "재설정 링크가 올바르지 않거나 만료됐습니다. 다시 요청해 주세요."),
    MAIL_DISABLED("AUTH_005", HttpStatus.SERVICE_UNAVAILABLE, "지금은 재설정 메일을 보낼 수 없습니다.");

    private final String code;
    private final HttpStatus status;
    private final String message;
}
