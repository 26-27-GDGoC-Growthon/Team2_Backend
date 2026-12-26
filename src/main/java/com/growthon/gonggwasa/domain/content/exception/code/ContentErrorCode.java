package com.growthon.gonggwasa.domain.content.exception.code;

import com.growthon.gonggwasa.global.exception.code.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ContentErrorCode implements ErrorCode {
    NOT_CONSENTED("CONTENT_001", HttpStatus.FORBIDDEN, "AI 판단에 동의하지 않았습니다. 설정에서 동의하면 사용할 수 있습니다."),
    TOO_MANY_JUDGEMENTS("CONTENT_002", HttpStatus.TOO_MANY_REQUESTS, "판단 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");

    private final String code;
    private final HttpStatus status;
    private final String message;
}
