package com.growthon.gonggwasa.domain.activity.exception.code;

import com.growthon.gonggwasa.global.exception.code.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ActivityErrorCode implements ErrorCode {
    ACTIVITY_NOT_FOUND("ACTIVITY_001", HttpStatus.NOT_FOUND, "활동 기록을 찾을 수 없습니다."),
    ACTIVITY_OVERLAP("ACTIVITY_002", HttpStatus.UNPROCESSABLE_ENTITY, "활동 시간이 기존 기록과 겹칩니다."),
    INVALID_ACTIVITY_TIME("ACTIVITY_003", HttpStatus.UNPROCESSABLE_ENTITY, "활동 시작/종료 시각이 올바르지 않습니다."),
    ACTIVITY_EVENT_CONFLICT("ACTIVITY_004", HttpStatus.CONFLICT, "이미 사용된 이벤트 ID입니다. 같은 요청을 다시 보내 주세요.");

    private final String code;
    private final HttpStatus status;
    private final String message;
}
