package com.growthon.gonggwasa.domain.device.entity;

import com.growthon.gonggwasa.domain.device.type.DevicePlatform;
import com.growthon.gonggwasa.domain.device.type.SensorState;
import com.growthon.gonggwasa.domain.user.entity.User;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "devices")
@Getter
@NoArgsConstructor
public class Device {
    private static final Set<String> SITE_READ = Set.of("OK", "DENIED", "ERROR");

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "user_id", nullable = false)
    private Long userId;
    /** 사용자가 탈퇴하면 DB에서 함께 삭제되도록 외래 키만 건다. 값은 userId로 읽고 쓴다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "user_id", nullable = false, insertable = false, updatable = false)
    @Getter(AccessLevel.NONE)
    private User user;
    @Column(name = "device_name", nullable = false, length = 100)
    private String deviceName;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private DevicePlatform platform;
    @Column(name = "helper_version", length = 50)
    private String helperVersion;
    @Enumerated(EnumType.STRING) @Column(name = "sensor_state")
    private SensorState sensorState;
    @Column(name = "hidden_at")
    private Instant hiddenAt;
    @Column(name = "vibration_supported")
    private Boolean vibrationSupported;
    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;
    /** Helper가 알린 Chrome 사이트 읽기 상태(OK / DENIED / ERROR). 알린 적이 없으면 null. PC Helper만 쓴다. */
    @Column(name = "site_read_status", length = 20)
    private String siteReadStatus;
    @Column(name = "last_seen_at")
    private Instant lastSeenAt;
    @Column(name = "revoked_at")
    private Instant revokedAt;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public Device(Long userId, String deviceName, DevicePlatform platform, String helperVersion, String tokenHash, Instant now) {
        this.userId = userId;
        this.deviceName = deviceName;
        this.platform = platform;
        this.helperVersion = helperVersion;
        this.tokenHash = tokenHash;
        this.createdAt = now;
    }

    public boolean isRevoked() { return revokedAt != null; }

    public void seen(String helperVersion, SensorState sensor, Boolean vibration, Boolean hidden, String siteRead, Instant now) {
        this.lastSeenAt = now;
        // 휴대폰만: 화면이 가려졌다고 알리면 처음 가려진 시각을 남기고, 아니면(켜져 있거나 예전 앱) 지운다.
        if (platform.isPhone()) this.hiddenAt = Boolean.TRUE.equals(hidden) ? (hiddenAt != null ? hiddenAt : now) : null;
        if (sensor != null && platform.isPhone()) this.sensorState = sensor;
        if (vibration != null && platform.isPhone()) this.vibrationSupported = vibration;
        if (helperVersion != null && !helperVersion.isBlank()) this.helperVersion = helperVersion;
        if (!platform.isPhone() && siteRead != null && SITE_READ.contains(siteRead)) this.siteReadStatus = siteRead;
    }

    public void revoke(Instant now) { this.revokedAt = now; }
}
