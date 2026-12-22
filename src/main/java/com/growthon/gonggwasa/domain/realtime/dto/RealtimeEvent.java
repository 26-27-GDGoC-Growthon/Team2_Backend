package com.growthon.gonggwasa.domain.realtime.dto;

import java.time.Instant;
import java.util.Map;

/**
 * 명세 18.3 공통 이벤트 형식. version은 사용자별로 증가해서, 클라이언트가 오래된 이벤트로 최신 상태를 덮어쓰지 않게 한다.
 * payload에는 개인 정보를 넣지 않고 식별자와 상태만 담는다(자세한 내용은 REST로 다시 조회한다).
 */
public record RealtimeEvent(String eventId, String type, Long sessionId, Instant occurredAt, long version, Map<String, Object> payload) {}
