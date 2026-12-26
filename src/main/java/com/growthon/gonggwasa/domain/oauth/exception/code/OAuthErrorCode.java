package com.growthon.gonggwasa.domain.oauth.exception.code;

import com.growthon.gonggwasa.global.exception.code.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum OAuthErrorCode implements ErrorCode {
    OAUTH_FAILED("OAUTH_001", HttpStatus.BAD_REQUEST, "소셜 로그인에 실패했습니다. 다시 시도해 주세요."),
    OAUTH_EMAIL_IN_USE("OAUTH_002", HttpStatus.CONFLICT, "이미 이메일로 가입된 계정입니다. 이메일로 로그인해 주세요."),
    OAUTH_PROVIDER_DISABLED("OAUTH_003", HttpStatus.NOT_FOUND, "사용할 수 없는 로그인 방식입니다."),
    OAUTH_CANCELLED("OAUTH_004", HttpStatus.BAD_REQUEST, "로그인을 취소했습니다.");

    private final String code;
    private final HttpStatus status;
    private final String message;
}
