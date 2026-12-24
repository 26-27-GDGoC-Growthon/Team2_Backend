package com.growthon.gonggwasa.domain.episode.exception.code;

import com.growthon.gonggwasa.global.exception.code.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum EpisodeErrorCode implements ErrorCode {
    EPISODE_NOT_FOUND("EPISODE_001", HttpStatus.NOT_FOUND, "딴짓 구간을 찾을 수 없습니다.");

    private final String code;
    private final HttpStatus status;
    private final String message;
}
