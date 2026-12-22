package com.growthon.gonggwasa.domain.realtime.service;

import com.growthon.gonggwasa.domain.realtime.dto.RealtimeEvent;
import com.growthon.gonggwasa.domain.realtime.type.RealtimeType;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.async.DeferredResult;

/**
 * 롱 폴링 방식의 실시간 알림. 사용자별로 최근 이벤트를 짧게 보관하고, 새 이벤트를 기다리는 요청(GET /api/realtime/events)을 붙들어 둔다.
 * 이벤트가 생기면 기다리던 요청에 바로 답하고, 없으면 일정 시간(기본 20초) 뒤 빈 응답을 준다. 요청이 기다리는 동안 서버 스레드는 쓰지 않는다.
 * 이벤트는 DB 트랜잭션이 커밋된 뒤에만 발행한다(롤백된 변경을 알리지 않도록).
 * 이벤트를 놓쳤을 수 있으면(처음 연결, 서버 재시작, 보관 범위를 넘어선 공백) reset=true로 알린다: 클라이언트는 REST로 현재 상태를 다시 조회한다.
 */
@Component
public class RealtimeHub {
    /** 요청한 쪽 종류: USER(웹), HELPER(PC Helper 기기), PHONE(휴대폰 기기) */
    public enum Kind { USER, HELPER, PHONE }

    /** version: 지금까지 발행된 마지막 버전(다음 요청의 since). reset: 이벤트를 놓쳤을 수 있으니 REST로 다시 조회하라는 뜻. */
    public record PollResponse(long version, boolean reset, List<RealtimeEvent> events) {}

    static final int MAX_BUFFER = 200;
    static final long MAX_AGE_SECONDS = 300;

    private record Waiter(Kind kind, Long deviceId, long since, DeferredResult<PollResponse> result) {}

    /** 한 사용자의 이벤트 흐름. 모든 필드는 이 객체의 락 안에서만 읽고 쓴다. */
    private static final class Stream {
        long version;
        final ArrayDeque<RealtimeEvent> buffer = new ArrayDeque<>();
        final List<Waiter> waiters = new ArrayList<>();
    }

    private final Map<Long, Stream> streams = new ConcurrentHashMap<>();
    private final Clock clock;
    private final long pollTimeoutMs;

    public RealtimeHub(Clock clock, @Value("${app.realtime.poll-timeout-ms:20000}") long pollTimeoutMs) {
        this.clock = clock;
        this.pollTimeoutMs = pollTimeoutMs;
    }

    /** 커밋 뒤에 사용자에게 이벤트를 발행한다. 트랜잭션 밖에서 부르면 바로 발행한다. */
    public void publish(Long userId, String type, Long sessionId, Map<String, Object> payload) {
        Runnable send = () -> send(userId, type, sessionId, payload);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { send.run(); }
            });
        } else {
            send.run();
        }
    }

    private void send(Long userId, String type, Long sessionId, Map<String, Object> payload) {
        Stream s = streams.computeIfAbsent(userId, k -> new Stream());
        List<Runnable> wake = new ArrayList<>();
        synchronized (s) {
            Instant now = clock.instant();
            s.version++;
            s.buffer.addLast(new RealtimeEvent(UUID.randomUUID().toString(), type, sessionId, now, s.version, payload == null ? Map.of() : payload));
            trim(s, now);
            for (Iterator<Waiter> it = s.waiters.iterator(); it.hasNext(); ) {
                Waiter w = it.next();
                List<RealtimeEvent> events = select(s, w.since(), w.kind());
                if (events.isEmpty()) continue; // 이 종류의 요청자에게는 필요 없는 이벤트
                it.remove();
                PollResponse r = new PollResponse(s.version, false, events);
                wake.add(() -> w.result().setResult(r));
            }
        }
        wake.forEach(Runnable::run); // 락 밖에서 깨운다
    }

    /**
     * since 이후의 이벤트를 기다린다. since가 없으면(처음 연결) 지금 버전을 알려 주며 바로 답한다.
     * 이미 이벤트가 있으면 바로, 없으면 시간 제한(기본 20초)까지 붙들어 둔다.
     */
    public DeferredResult<PollResponse> poll(Long userId, Kind kind, Long deviceId, Long since) {
        DeferredResult<PollResponse> result = new DeferredResult<>(pollTimeoutMs);
        Stream s = streams.computeIfAbsent(userId, k -> new Stream());
        PollResponse ready;
        synchronized (s) {
            ready = immediate(s, kind, since);
            if (ready == null) {
                Waiter w = new Waiter(kind, deviceId, since, result);
                s.waiters.add(w);
                result.onTimeout(() -> {
                    PollResponse r;
                    synchronized (s) {
                        s.waiters.remove(w);
                        r = new PollResponse(s.version, false, select(s, w.since(), w.kind()));
                    }
                    result.setResult(r);
                });
                Runnable forget = () -> { synchronized (s) { s.waiters.remove(w); } };
                result.onCompletion(forget);
                result.onError(e -> forget.run());
            }
        }
        if (ready != null) result.setResult(ready);
        return result;
    }

    /** 해당 기기의 대기 요청을 깨운다(기기 해제 직후 토큰이 폐기되었으므로, 다음 요청은 인증에서 거절된다). */
    public void disconnectDevice(Long userId, Long deviceId) {
        Stream s = streams.get(userId);
        if (s == null) return;
        List<Waiter> gone = new ArrayList<>();
        PollResponse r;
        synchronized (s) {
            for (Iterator<Waiter> it = s.waiters.iterator(); it.hasNext(); ) {
                Waiter w = it.next();
                if (deviceId.equals(w.deviceId())) { it.remove(); gone.add(w); }
            }
            r = new PollResponse(s.version, true, List.of());
        }
        gone.forEach(w -> w.result().setResult(r));
    }

    /** 기다리지 않고 바로 답할 수 있으면 그 응답, 기다려야 하면 null. */
    private PollResponse immediate(Stream s, Kind kind, Long since) {
        if (since == null || since > s.version) return new PollResponse(s.version, true, List.of()); // 처음 연결 또는 서버가 다시 시작됨
        if (since == s.version) return null;
        RealtimeEvent first = s.buffer.peekFirst();
        if (first == null || first.version() > since + 1) return new PollResponse(s.version, true, List.of()); // 보관 범위를 넘어선 공백
        return new PollResponse(s.version, false, select(s, since, kind)); // 이 요청자에게 필요한 이벤트가 없으면 빈 목록으로 버전만 올린다
    }

    private static List<RealtimeEvent> select(Stream s, long since, Kind kind) {
        List<RealtimeEvent> out = new ArrayList<>();
        for (RealtimeEvent e : s.buffer) {
            if (e.version() > since && allowed(kind, e.type())) out.add(e);
        }
        return out;
    }

    private static void trim(Stream s, Instant now) {
        Instant oldest = now.minusSeconds(MAX_AGE_SECONDS);
        while (s.buffer.size() > MAX_BUFFER || (!s.buffer.isEmpty() && s.buffer.peekFirst().occurredAt().isBefore(oldest))) {
            s.buffer.removeFirst();
        }
    }

    static boolean allowed(Kind kind, String type) {
        return switch (kind) {
            case USER -> true;
            case HELPER -> RealtimeType.FOR_HELPER.contains(type);
            case PHONE -> RealtimeType.FOR_PHONE.contains(type);
        };
    }
}
