package com.growthon.gonggwasa.domain.session.exception.code;

import com.growthon.gonggwasa.global.exception.code.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum SessionErrorCode implements ErrorCode {
    SESSION_NOT_FOUND("SESSION_001", HttpStatus.NOT_FOUND, "공부 세션을 찾을 수 없습니다."),
    ACTIVE_SESSION_ALREADY_EXISTS("SESSION_002", HttpStatus.CONFLICT, "이미 진행 중인 공부가 있습니다."),
    INVALID_SESSION_STATE("SESSION_003", HttpStatus.CONFLICT, "현재 공부 상태에서 수행할 수 없는 작업입니다.");

    private final String code;
    private final HttpStatus status;
    private final String message;
}
