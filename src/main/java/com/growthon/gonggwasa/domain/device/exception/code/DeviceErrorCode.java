package com.growthon.gonggwasa.domain.device.exception.code;

import com.growthon.gonggwasa.global.exception.code.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum DeviceErrorCode implements ErrorCode {
    DEVICE_NOT_FOUND("DEVICE_001", HttpStatus.NOT_FOUND, "기기를 찾을 수 없습니다."),
    PAIRING_CODE_INVALID("DEVICE_002", HttpStatus.BAD_REQUEST, "연결 코드가 올바르지 않거나 만료됐어요."),
    DEVICE_LIMIT_REACHED("DEVICE_003", HttpStatus.CONFLICT, "연결할 수 있는 기기 수를 넘었어요. 사용하지 않는 기기를 먼저 해제하세요."),
    TOO_MANY_ATTEMPTS("DEVICE_004", HttpStatus.TOO_MANY_REQUESTS, "시도가 너무 많아요. 잠시 후 다시 시도하세요."),
    LINK_NOT_FOUND("DEVICE_005", HttpStatus.NOT_FOUND, "연결 요청을 찾을 수 없습니다."),
    LINK_INVALID("DEVICE_006", HttpStatus.BAD_REQUEST, "연결 요청이 만료됐거나 이미 처리됐어요. Helper에서 다시 시작해 주세요.");

    private final String code;
    private final HttpStatus status;
    private final String message;
}
