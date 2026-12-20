package com.growthon.gonggwasa.global.exception.logging;

import com.growthon.gonggwasa.global.exception.response.ErrorResponse;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NullMarked;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

@Slf4j
@NullMarked
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ExceptionLogger {
    private static final String LOG_FORMAT = "[{}] status: {}, code: {}";

    public static void logException(
            Exception e,
            HttpStatusCode status,
            ErrorResponse errorResponse
    ) {
        String exceptionName = e.getClass().getSimpleName();
        int statusCode = status.value();
        String code = errorResponse.code();

        if (status.is5xxServerError()) {
            log.error(LOG_FORMAT, exceptionName, statusCode, code, e);
        } else if (statusCode == HttpStatus.NOT_FOUND.value()) {
            log.info(LOG_FORMAT, exceptionName, statusCode, code);
        } else {
            log.warn(LOG_FORMAT, exceptionName, statusCode, code);
        }
    }
}
