package com.growthon.gonggwasa.global.exception.handler;

import com.growthon.gonggwasa.global.exception.CustomException;
import com.growthon.gonggwasa.global.exception.code.CommonErrorCode;
import com.growthon.gonggwasa.global.exception.code.ErrorCode;
import com.growthon.gonggwasa.global.exception.logging.ExceptionLogger;
import com.growthon.gonggwasa.global.exception.response.ErrorResponse;
import com.growthon.gonggwasa.global.exception.response.ValidationError;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.List;

@NullMarked
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    // 비즈니스 예외 처리
    @ExceptionHandler(CustomException.class)
    public @Nullable ResponseEntity<Object> handleCustomException(
            CustomException e,
            WebRequest request
    ) {
        return buildResponse(e, e.getErrorCode(), request);
    }

    // DTO 유효성 검증 실패 처리
    @Override
    protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {
        ErrorResponse response = ErrorResponse.of(
                CommonErrorCode.INVALID_INPUT_VALUE,
                ValidationError.from(e)
        );

        return handleExceptionInternal(e, response, headers, status, request);
    }

    // 메서드 파라미터 유효성 검증 실패 처리
    @Override
    protected @Nullable ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException e,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {
        ErrorResponse response = e.isForReturnValue()
                ? ErrorResponse.from(CommonErrorCode.INTERNAL_SERVER_ERROR)
                : ErrorResponse.of(CommonErrorCode.INVALID_INPUT_VALUE, ValidationError.from(e));

        return handleExceptionInternal(e, response, headers, status, request);
    }

    // 잘못된 요청 본문 처리
    @Override
    protected @Nullable ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException e,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {
        ErrorResponse response = ErrorResponse.from(CommonErrorCode.INVALID_REQUEST_BODY);

        return handleExceptionInternal(e, response, headers, status, request);
    }

    // 낙관적 락 충돌 처리
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public @Nullable ResponseEntity<Object> handleOptimisticLockingFailure(
            OptimisticLockingFailureException e,
            WebRequest request
    ) {
        return buildResponse(e, CommonErrorCode.CONFLICT, request);
    }

    // 인증 실패 처리
    @ExceptionHandler(AuthenticationException.class)
    public @Nullable ResponseEntity<Object> handleAuthenticationException(
            AuthenticationException e,
            WebRequest request
    ) {
        return buildResponse(e, CommonErrorCode.UNAUTHORIZED, request);
    }

    // 접근 권한 없음 처리
    @ExceptionHandler(AccessDeniedException.class)
    public @Nullable ResponseEntity<Object> handleAccessDeniedException(
            AccessDeniedException e,
            WebRequest request
    ) {
        return buildResponse(e, CommonErrorCode.FORBIDDEN, request);
    }

    // 예상하지 못한 예외 처리
    @ExceptionHandler(Exception.class)
    public @Nullable ResponseEntity<Object> handleUnexpectedException(
            Exception e,
            WebRequest request
    ) {
        return buildResponse(e, CommonErrorCode.INTERNAL_SERVER_ERROR, request);
    }

    // 공통 예외 응답 처리
    @Override
    protected @Nullable ResponseEntity<Object> handleExceptionInternal(
            Exception e,
            @Nullable Object body,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {
        ErrorResponse errorResponse = body instanceof ErrorResponse response
                ? response
                : resolveErrorResponse(status);

        HttpHeaders responseHeaders = resolveHeaders(headers, status);

        ExceptionLogger.logException(e, status, errorResponse);

        return super.handleExceptionInternal(
                e, errorResponse, responseHeaders, status, request
        );
    }

    // 에러 코드 기반 응답 생성
    private @Nullable ResponseEntity<Object> buildResponse(
            Exception e,
            ErrorCode errorCode,
            WebRequest request
    ) {
        return handleExceptionInternal(
                e,
                ErrorResponse.from(errorCode),
                HttpHeaders.EMPTY,
                errorCode.getStatus(),
                request
        );
    }

    // HTTP 상태 코드에 따른 기본 에러 응답 생성
    private ErrorResponse resolveErrorResponse(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> ErrorResponse.from(CommonErrorCode.INVALID_INPUT_VALUE);
            case 401 -> ErrorResponse.from(CommonErrorCode.UNAUTHORIZED);
            case 403 -> ErrorResponse.from(CommonErrorCode.FORBIDDEN);
            case 404 -> ErrorResponse.from(CommonErrorCode.RESOURCE_NOT_FOUND);
            case 405 -> ErrorResponse.from(CommonErrorCode.METHOD_NOT_ALLOWED);
            case 409 -> ErrorResponse.from(CommonErrorCode.CONFLICT);
            case 415 -> ErrorResponse.from(CommonErrorCode.UNSUPPORTED_MEDIA_TYPE);
            case 500 -> ErrorResponse.from(CommonErrorCode.INTERNAL_SERVER_ERROR);
            default -> new ErrorResponse(
                    "HTTP_" + status.value(),
                    "요청을 처리할 수 없습니다.",
                    List.of()
            );
        };
    }

    // HTTP 응답 헤더 처리
    private HttpHeaders resolveHeaders(HttpHeaders headers, HttpStatusCode status) {
        HttpHeaders responseHeaders = HttpHeaders.copyOf(headers);

        if (status.value() == HttpStatus.UNAUTHORIZED.value()
                && !responseHeaders.containsHeader(HttpHeaders.WWW_AUTHENTICATE)) {
            responseHeaders.set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }

        return responseHeaders;
    }
}
