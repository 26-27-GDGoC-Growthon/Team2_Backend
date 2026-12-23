package com.growthon.gonggwasa.domain.webfocus.service;

import com.growthon.gonggwasa.domain.webfocus.dto.WebFocusResponse;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 지금 공과사 웹 화면이 브라우저에서 보이고 있는지를 Helper에 알려 준다. 웹은 화면을 보는 동안 몇 초마다 알리고, 떠나면 지운다.
 * Helper는 이 값을 읽어 공과사 화면을 보는 시간을 기록에서 뺀다. 짧게 사는 상태라 서버 메모리에만 둔다.
 */
@Service
@RequiredArgsConstructor
public class WebFocusService {
    /** 이 시간(초) 안에 알림이 없으면 화면을 떠난 것으로 본다. */
    private static final long TTL_SECONDS = 5;

    private final Map<Long, Instant> focused = new ConcurrentHashMap<>();
    private final Clock clock;

    public void enter(Long userId) {
        focused.put(userId, clock.instant());
    }

    public void leave(Long userId) {
        focused.remove(userId);
    }

    public WebFocusResponse status(Long userId) {
        Instant at = focused.get(userId);
        if (at == null) {
            return new WebFocusResponse(false);
        }
        if (!at.isAfter(clock.instant().minusSeconds(TTL_SECONDS))) {
            // 그사이 새로 들어온 알림은 지우지 않도록 읽은 값과 같을 때만 지운다.
            focused.remove(userId, at);
            return new WebFocusResponse(false);
        }
        return new WebFocusResponse(true);
    }
}
