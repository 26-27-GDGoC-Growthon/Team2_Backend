package com.growthon.gonggwasa.domain.user.exception.code;

import com.growthon.gonggwasa.global.exception.code.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum UserErrorCode implements ErrorCode {
    USER_NOT_FOUND("USER_001", HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다."),
    DUPLICATE_EMAIL("USER_002", HttpStatus.CONFLICT, "이미 가입된 이메일입니다.");

    private final String code;
    private final HttpStatus status;
    private final String message;
}
