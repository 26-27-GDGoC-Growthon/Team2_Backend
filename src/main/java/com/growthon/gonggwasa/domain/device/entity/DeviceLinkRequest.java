package com.growthon.gonggwasa.domain.device.entity;

import com.growthon.gonggwasa.domain.device.type.DevicePlatform;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Helper의 "웹에서 연결하기" 요청. 로그인한 사용자가 웹에서 승인하면 Helper가 기기 토큰을 받는다. */
@Entity
@Table(name = "device_link_requests")
@Getter
@NoArgsConstructor
public class DeviceLinkRequest {
    public enum Status { PENDING, APPROVED, DENIED, CONSUMED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "request_id", nullable = false, unique = true, length = 40)
    private String requestId;
    @Column(name = "poll_hash", nullable = false, length = 64)
    private String pollHash;
    @Column(name = "confirm_code", nullable = false, length = 8)
    private String confirmCode;
    @Column(name = "device_name", nullable = false, length = 100)
    private String deviceName;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private DevicePlatform platform;
    @Column(name = "helper_version", length = 50)
    private String helperVersion;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 12)
    private Status status;
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    public DeviceLinkRequest(String requestId, String pollHash, String confirmCode, String deviceName,
                             DevicePlatform platform, String helperVersion, Instant now, Instant expiresAt) {
        this.requestId = requestId;
        this.pollHash = pollHash;
        this.confirmCode = confirmCode;
        this.deviceName = deviceName;
        this.platform = platform;
        this.helperVersion = helperVersion;
        this.status = Status.PENDING;
        this.createdAt = now;
        this.expiresAt = expiresAt;
    }
}
