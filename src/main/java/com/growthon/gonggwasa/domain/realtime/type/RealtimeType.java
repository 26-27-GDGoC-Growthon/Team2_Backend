package com.growthon.gonggwasa.domain.realtime.type;

import java.util.Set;

/** 명세 18.2 주요 이벤트. */
public final class RealtimeType {
    public static final String SESSION_STARTED = "SESSION_STARTED";
    public static final String SESSION_PAUSED = "SESSION_PAUSED";
    public static final String SESSION_RESUMED = "SESSION_RESUMED";
    public static final String SESSION_COMPLETED = "SESSION_COMPLETED";
    public static final String ACTIVITY_STARTED = "ACTIVITY_STARTED";
    public static final String ACTIVITY_UPDATED = "ACTIVITY_UPDATED";
    public static final String ACTIVITY_ENDED = "ACTIVITY_ENDED";
    public static final String DISTRACTION_DETECTED = "DISTRACTION_DETECTED";
    public static final String DISTRACTION_ALERTED = "DISTRACTION_ALERTED";
    public static final String NOTIFICATION_SETTINGS_UPDATED = "NOTIFICATION_SETTINGS_UPDATED";
    public static final String HELPER_CONNECTED = "HELPER_CONNECTED";
    public static final String HELPER_DISCONNECTED = "HELPER_DISCONNECTED";

    /** PC Helper가 받는 이벤트: 세션 상태와 규칙·설정 변경(감지 시작/중단과 분류에 필요한 것). */
    public static final Set<String> FOR_HELPER = Set.of(SESSION_STARTED, SESSION_PAUSED, SESSION_RESUMED, SESSION_COMPLETED,
            NOTIFICATION_SETTINGS_UPDATED);
    /** 휴대폰이 받는 이벤트: 세션 상태와 Helper 연결 상태. */
    public static final Set<String> FOR_PHONE = Set.of(SESSION_STARTED, SESSION_PAUSED, SESSION_RESUMED, SESSION_COMPLETED,
            HELPER_CONNECTED, HELPER_DISCONNECTED);

    private RealtimeType() {}
}
