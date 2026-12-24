package com.growthon.gonggwasa.domain.device.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PollLinkRequest(@NotBlank @Size(max = 100) String pollToken) {
}
