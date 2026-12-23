package com.growthon.gonggwasa.domain.session.dto;

import com.growthon.gonggwasa.domain.session.type.StudyType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateSessionRequest(
        @NotBlank(message = "공부 목적을 입력해 주세요.")
        @Size(max = 255, message = "공부 목적은 255자 이하여야 합니다.")
        String goal,

        @NotNull(message = "공부 유형을 선택해 주세요.")
        StudyType studyType
) {
}
