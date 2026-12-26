package com.growthon.gonggwasa.domain.user.dto;

import com.growthon.gonggwasa.global.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateNameRequest(
        @NotBlank(message = "이름을 입력해 주세요.")
        @Size(
                min = 2,
                max = 50,
                message = "이름은 2자 이상 50자 이하여야 합니다."
        )
        @Pattern(
                regexp = ValidationPatterns.NAME,
                message = "이름은 한글, 영문, 숫자만 사용할 수 있습니다."
        )
        String name
) {
}
