package com.growthon.gonggwasa.domain.session.dto;

import com.growthon.gonggwasa.domain.session.entity.StudySession;
import com.growthon.gonggwasa.domain.session.type.SessionStatus;
import com.growthon.gonggwasa.domain.session.type.StudyType;
import java.time.Instant;

/**
 * accumulatedBreakSeconds는 끝난 휴식만 합친 값이다. currentBreakStartedAt이 있으면 클라이언트가 (지금 - 그 시각)을 더한다.
 * 경과 시간은 항상 시각으로 계산하고 틱 카운터를 쓰지 않는다.
 */
public record SessionResponse(
        Long id,
        String goal,
        StudyType studyType,
        SessionStatus status,
        Instant startedAt,
        Instant endedAt,
        long accumulatedBreakSeconds,
        Instant currentBreakStartedAt,
        Instant serverTime,
        int distractionCount,
        int unknownCount,
        String memo
) {
    public static SessionResponse of(
            StudySession session,
            long accumulatedBreakSeconds,
            Instant currentBreakStartedAt,
            Instant serverTime,
            int distractionCount,
            int unknownCount
    ) {
        return new SessionResponse(
                session.getId(),
                session.getGoal(),
                session.getStudyType(),
                session.getStatus(),
                session.getStartedAt(),
                session.getEndedAt(),
                accumulatedBreakSeconds,
                currentBreakStartedAt,
                serverTime,
                distractionCount,
                unknownCount,
                session.getMemo()
        );
    }
}
