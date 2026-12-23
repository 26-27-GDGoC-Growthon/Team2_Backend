package com.growthon.gonggwasa.domain.studyprep.service;

import com.growthon.gonggwasa.domain.studyprep.dto.StudyPrepResponse;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 노트북이 지금 공부 준비 화면에 있는지를 휴대폰에 알려 준다. 노트북은 화면을 열어 둔 동안 몇 초마다 알리고, 떠나면 지운다.
 * 서버 한 대 기준의 짧게 사는 상태라 메모리에만 둔다(재시작하면 노트북이 몇 초 안에 다시 알린다).
 */
@Service
@RequiredArgsConstructor
public class StudyPrepService {
    /** 이 시간(초) 안에 알림이 없으면 준비 화면을 떠난 것으로 본다. */
    private static final long TTL_SECONDS = 12;

    /** at: 마지막 알림 시각, flipAt: 뒤집기 안내가 떠 있다고 마지막으로 알린 시각(없으면 null) */
    private record Prep(Instant at, Instant flipAt) {
    }

    private final Map<Long, Prep> preparing = new ConcurrentHashMap<>();
    private final Clock clock;

    public void enter(Long userId, boolean flip) {
        Instant now = clock.instant();
        preparing.put(userId, new Prep(now, flip ? now : null));
    }

    public void leave(Long userId) {
        preparing.remove(userId);
    }

    public StudyPrepResponse status(Long userId) {
        Prep prep = preparing.get(userId);
        if (prep == null) {
            return new StudyPrepResponse(false, false);
        }
        if (!prep.at().isAfter(clock.instant().minusSeconds(TTL_SECONDS))) {
            // 그사이 새로 들어온 알림은 지우지 않도록 읽은 값과 같을 때만 지운다.
            preparing.remove(userId, prep);
            return new StudyPrepResponse(false, false);
        }
        return new StudyPrepResponse(true, prep.flipAt() != null);
    }
}
