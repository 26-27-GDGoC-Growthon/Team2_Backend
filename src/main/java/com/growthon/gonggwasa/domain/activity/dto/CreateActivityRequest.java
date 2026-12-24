package com.growthon.gonggwasa.domain.activity.dto;

import com.growthon.gonggwasa.domain.activity.type.Classification;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record CreateActivityRequest(
        @NotBlank(message = "이벤트 ID를 입력해 주세요.")
        @Size(max = 64, message = "이벤트 ID는 64자 이하여야 합니다.")
        String eventId,

        @NotBlank(message = "프로그램 ID를 입력해 주세요.")
        @Size(max = 255, message = "프로그램 ID는 255자 이하여야 합니다.")
        String appId,

        @NotBlank(message = "프로그램 이름을 입력해 주세요.")
        @Size(max = 255, message = "프로그램 이름은 255자 이하여야 합니다.")
        String appName,

        @NotNull(message = "시작 시각을 입력해 주세요.")
        Instant startedAt,

        @NotNull(message = "종료 시각을 입력해 주세요.")
        Instant endedAt,

        @NotNull(message = "분류를 입력해 주세요.")
        Classification classification,

        /** Helper가 정한 딴짓 구간 키(선택). 딴짓 후보일 때만 쓴다. */
        @Size(max = 64, message = "딴짓 구간 키는 64자 이하여야 합니다.")
        String episodeKey
) {
}
