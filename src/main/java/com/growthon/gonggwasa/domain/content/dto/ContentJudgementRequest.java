package com.growthon.gonggwasa.domain.content.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ContentJudgementRequest(
        @NotNull(message = "세션 ID를 입력해 주세요.")
        Long sessionId,

        @NotBlank(message = "사이트 이름을 입력해 주세요.")
        @Size(max = 50, message = "사이트 이름은 50자 이하여야 합니다.")
        String site,

        @NotBlank(message = "페이지 제목을 입력해 주세요.")
        @Size(max = 500, message = "페이지 제목은 500자 이하여야 합니다.")
        String title
) {
}
