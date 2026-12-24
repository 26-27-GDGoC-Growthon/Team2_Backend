package com.growthon.gonggwasa.domain.content.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** site가 true면 웹사이트, 아니면 일반 프로그램이다. */
public record ProgramJudgementRequest(
        @NotNull(message = "세션 ID를 입력해 주세요.")
        Long sessionId,

        @NotBlank(message = "프로그램 이름을 입력해 주세요.")
        @Size(max = 200, message = "프로그램 이름은 200자 이하여야 합니다.")
        String name,

        Boolean site
) {
}
