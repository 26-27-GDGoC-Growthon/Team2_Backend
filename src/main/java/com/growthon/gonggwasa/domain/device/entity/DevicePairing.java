package com.growthon.gonggwasa.domain.device.entity;

import com.growthon.gonggwasa.domain.device.type.PairingKind;
import com.growthon.gonggwasa.domain.user.entity.User;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "device_pairings")
@Getter
@NoArgsConstructor
public class DevicePairing {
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
    @Column(name = "code_hash", nullable = false, unique = true, length = 64)
    private String codeHash;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private PairingKind kind;
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
    @Column(name = "used_at")
    private Instant usedAt;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public DevicePairing(Long userId, PairingKind kind, String codeHash, Instant expiresAt, Instant now) {
        this.userId = userId;
        this.kind = kind;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
        this.createdAt = now;
    }
}
