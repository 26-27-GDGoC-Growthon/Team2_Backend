package com.growthon.gonggwasa.global.exception.response;

import com.growthon.gonggwasa.global.exception.code.CommonErrorCode;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.MethodParameter;
import org.springframework.util.StringUtils;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.util.ArrayList;
import java.util.List;

@NullMarked
public record ValidationError(
        @Nullable String field,
        String message
) {
    // DTO 유효성 검증 오류 변환
    public static List<ValidationError> from(MethodArgumentNotValidException e) {
        return e.getBindingResult()
                .getAllErrors()
                .stream()
                .map(ValidationError::from)
                .toList();
    }

    // 메서드 파라미터 유효성 검증 오류 변환
    public static List<ValidationError> from(HandlerMethodValidationException e) {
        List<ValidationError> errors = new ArrayList<>();

        e.getParameterValidationResults().forEach(result -> {
            String field = resolveParameterName(result.getMethodParameter());

            result.getResolvableErrors().forEach(error ->
                    errors.add(ValidationError.of(field, error))
            );
        });

        e.getCrossParameterValidationResults().forEach(error ->
                errors.add(ValidationError.of(null, error))
        );

        return List.copyOf(errors);
    }

    // 필드 및 객체 단위 검증 오류 변환
    public static ValidationError from(ObjectError error) {
        if (error instanceof FieldError fieldError) {
            return new ValidationError(
                    fieldError.getField(),
                    fieldError.isBindingFailure()
                            ? CommonErrorCode.INVALID_INPUT_VALUE.getMessage()
                            : resolveMessage(fieldError)
            );
        }

        return new ValidationError(null, resolveMessage(error));
    }

    // 파라미터 검증 오류 변환
    public static ValidationError of(
            @Nullable String field,
            MessageSourceResolvable error
    ) {
        if (error instanceof ObjectError objectError) {
            return from(objectError);
        }

        return new ValidationError(field, resolveMessage(error));
    }

    // 검증 오류 메시지 추출
    private static String resolveMessage(MessageSourceResolvable error) {
        String message = error.getDefaultMessage();

        return StringUtils.hasText(message)
                ? message
                : CommonErrorCode.INVALID_INPUT_VALUE.getMessage();
    }

    // 요청 파라미터 이름 추출
    private static @Nullable String resolveParameterName(MethodParameter parameter) {
        RequestParam requestParam = parameter.getParameterAnnotation(RequestParam.class);

        if (requestParam != null) {
            if (StringUtils.hasText(requestParam.name())) {
                return requestParam.name();
            }

            if (StringUtils.hasText(requestParam.value())) {
                return requestParam.value();
            }
        }

        PathVariable pathVariable = parameter.getParameterAnnotation(PathVariable.class);

        if (pathVariable != null) {
            if (StringUtils.hasText(pathVariable.name())) {
                return pathVariable.name();
            }

            if (StringUtils.hasText(pathVariable.value())) {
                return pathVariable.value();
            }
        }

        return parameter.getParameterName();
    }
}
