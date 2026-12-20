package com.growthon.gonggwasa.global.exception.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.growthon.gonggwasa.global.exception.code.ErrorCode;

import java.util.List;

public record ErrorResponse(
        String code,
        String message,
        @JsonInclude(JsonInclude.Include.NON_EMPTY)
        List<ValidationError> errors
) {
    public static ErrorResponse from(ErrorCode errorCode) {
        return new ErrorResponse(
                errorCode.getCode(),
                errorCode.getMessage(),
                List.of()
        );
    }

    public static ErrorResponse of(
            ErrorCode errorCode,
            String message
    ) {
        return new ErrorResponse(
                errorCode.getCode(),
                message,
                List.of()
        );
    }

    public static ErrorResponse of(
            ErrorCode errorCode,
            List<ValidationError> errors
    ) {
        return new ErrorResponse(
                errorCode.getCode(),
                errorCode.getMessage(),
                List.copyOf(errors)
        );
    }
}
