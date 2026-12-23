package com.growthon.gonggwasa.domain.session.dto;

import com.growthon.gonggwasa.domain.session.entity.StudyBreak;
import java.time.Instant;

public record BreakResponse(Instant startedAt, Instant endedAt) {
    public static BreakResponse from(StudyBreak studyBreak) {
        return new BreakResponse(studyBreak.getStartedAt(), studyBreak.getEndedAt());
    }
}
