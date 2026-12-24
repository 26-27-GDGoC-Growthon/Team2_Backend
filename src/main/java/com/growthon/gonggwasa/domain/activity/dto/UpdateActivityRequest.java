package com.growthon.gonggwasa.domain.activity.dto;

import com.growthon.gonggwasa.domain.activity.type.Classification;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** 보내지 않은(null) 항목은 바꾸지 않는다. */
public record UpdateActivityRequest(
        Classification classification,

        @Size(max = 255, message = "사유는 255자 이하여야 합니다.")
        String reason,

        Instant startedAt,
        Instant endedAt
) {
}
