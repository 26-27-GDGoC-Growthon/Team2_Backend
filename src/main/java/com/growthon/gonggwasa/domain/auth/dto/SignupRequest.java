package com.growthon.gonggwasa.domain.auth.dto;

import com.growthon.gonggwasa.global.validation.ValidationPatterns;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignupRequest(
        @NotBlank(message = "이메일을 입력해 주세요.")
        @Email(
                regexp = ValidationPatterns.EMAIL,
                message = "올바른 이메일 형식을 입력해 주세요."
        )
        @Size(max = 254, message = "이메일은 254자 이하여야 합니다.")
        String email,

        @NotBlank(message = "비밀번호를 입력해 주세요.")
        @Size(
                min = 15,
                max = 72,
                message = "비밀번호는 15자 이상 72자 이하여야 합니다."
        )
        @Pattern(
                regexp = ValidationPatterns.PASSWORD,
                message = "비밀번호는 공백 없이 영문, 숫자, ASCII 특수문자만 사용할 수 있습니다."
        )
        String password,

        @NotBlank(message = "닉네임을 입력해 주세요.")
        @Size(
                min = 2,
                max = 50,
                message = "닉네임은 2자 이상 50자 이하여야 합니다."
        )
        @Pattern(
                regexp = ValidationPatterns.NICKNAME,
                message = "닉네임은 한글, 영문, 숫자만 사용할 수 있습니다."
        )
        String nickname,

        /** AI 판단 동의(선택). 보내지 않으면 동의하지 않은 것으로 본다. */
        Boolean programCheckConsent,

        Boolean contentCheckConsent
) {
}
