package com.growthon.gonggwasa.domain.session.dto;

import com.growthon.gonggwasa.domain.session.type.StudyType;
import jakarta.validation.constraints.Size;

/** 보내지 않은(null) 항목은 바꾸지 않는다. memo를 빈 문자열로 보내면 소감을 지운다. */
public record UpdateSessionRequest(
        @Size(max = 255, message = "공부 목적은 255자 이하여야 합니다.")
        String goal,

        StudyType studyType,

        @Size(max = 1000, message = "소감은 1000자 이하여야 합니다.")
        String memo
) {
}

