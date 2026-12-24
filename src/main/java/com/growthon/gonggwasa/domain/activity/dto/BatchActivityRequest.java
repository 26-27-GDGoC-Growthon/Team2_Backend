package com.growthon.gonggwasa.domain.activity.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record BatchActivityRequest(
        @NotNull(message = "활동 기록 목록을 입력해 주세요.")
        @Size(min = 1, max = 200, message = "활동 기록은 한 번에 1개 이상 200개 이하로 보낼 수 있습니다.")
        List<@NotNull @Valid CreateActivityRequest> activities
) {
}
