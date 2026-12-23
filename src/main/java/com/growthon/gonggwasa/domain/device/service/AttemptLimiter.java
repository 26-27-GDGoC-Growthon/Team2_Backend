package com.growthon.gonggwasa.domain.device.service;

import com.growthon.gonggwasa.domain.device.exception.code.DeviceErrorCode;
import com.growthon.gonggwasa.global.exception.CustomException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * 연결 코드 대입 공격 방어: 같은 주소에서 최근 WINDOW 동안 MAX_FAILURES번 실패하면 막는다.
 * 서버 한 대 기준의 메모리 제한이다(여러 대로 늘리면 공유 저장소가 필요). 프록시 뒤에서는
 * 실제 클라이언트 주소를 서버가 신뢰할 수 있게 설정해야 한다.
 */
@Component
public class AttemptLimiter {
    static final int MAX_FAILURES = 10;
    static final Duration WINDOW = Duration.ofMinutes(10);

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();
    private final Clock clock;

    public AttemptLimiter(Clock clock) { this.clock = clock; }

    public void check(String key) {
        Deque<Instant> q = failures.get(key);
        if (q == null) return;
        synchronized (q) {
            prune(q);
            if (q.size() >= MAX_FAILURES) throw new CustomException(DeviceErrorCode.TOO_MANY_ATTEMPTS);
            if (q.isEmpty()) failures.remove(key, q);
        }
    }

    public void recordFailure(String key) {
        Deque<Instant> q = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            prune(q);
            q.addLast(clock.instant());
        }
    }

    private void prune(Deque<Instant> q) {
        Instant cutoff = clock.instant().minus(WINDOW);
        while (!q.isEmpty() && q.peekFirst().isBefore(cutoff)) q.pollFirst();
    }
}
