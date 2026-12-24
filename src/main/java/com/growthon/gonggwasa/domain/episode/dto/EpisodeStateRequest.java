package com.growthon.gonggwasa.domain.episode.dto;

import com.growthon.gonggwasa.domain.episode.type.EpisodeStatus;
import java.time.Instant;

/** Helper가 보내는 흐름 상태. 보낸 값만 반영하며 되돌아가는 값은 무시한다. */
public record EpisodeStateRequest(EpisodeStatus status, Instant firstAlertedAt, Instant lastAlertedAt) {
}
