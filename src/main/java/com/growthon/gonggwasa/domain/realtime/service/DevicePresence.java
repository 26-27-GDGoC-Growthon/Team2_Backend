package com.growthon.gonggwasa.domain.realtime.service;

import com.growthon.gonggwasa.domain.realtime.type.RealtimeType;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * 기기의 연결 상태 변화(HELPER_CONNECTED / HELPER_DISCONNECTED)를 한 번씩만 알린다.
 * 하트비트가 들어오면 연결됨, 일정 시간 하트비트가 없으면(DevicePresenceSweeper) 끊김, 해제하면 끊김.
 */
@Component
public class DevicePresence {
    private final Map<Long, Boolean> connected = new ConcurrentHashMap<>();
    private final RealtimeHub hub;

    public DevicePresence(RealtimeHub hub) { this.hub = hub; }

    public void heartbeat(Long userId, Long deviceId, String platform) {
        if (!Boolean.TRUE.equals(connected.put(deviceId, true))) {
            hub.publish(userId, RealtimeType.HELPER_CONNECTED, null, Map.of("deviceId", deviceId, "platform", platform));
        }
    }

    public void lost(Long userId, Long deviceId, String platform) {
        if (Boolean.TRUE.equals(connected.put(deviceId, false))) {
            hub.publish(userId, RealtimeType.HELPER_DISCONNECTED, null, Map.of("deviceId", deviceId, "platform", platform));
        }
    }

    public void revoked(Long userId, Long deviceId, String platform) {
        Boolean was = connected.remove(deviceId);
        if (Boolean.TRUE.equals(was)) {
            hub.publish(userId, RealtimeType.HELPER_DISCONNECTED, null, Map.of("deviceId", deviceId, "platform", platform));
        }
        hub.disconnectDevice(userId, deviceId);
    }
}
