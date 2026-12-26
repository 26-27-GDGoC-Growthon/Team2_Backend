package com.growthon.gonggwasa.domain.oauth.entity;

import com.growthon.gonggwasa.domain.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** 소셜 로그인 직후 브라우저 주소로 넘기는 일회용 코드. 원문은 저장하지 않고 해시만 둔다. */
@Entity
@Table(name = "oauth_login_codes")
@Getter
@NoArgsConstructor
public class OAuthLoginCode {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code_hash", nullable = false, unique = true, length = 64)
    private String codeHash;

    // 사용자가 탈퇴하면 DB에서 함께 삭제된다.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    public OAuthLoginCode(String codeHash, User user, Instant expiresAt) {
        this.codeHash = codeHash;
        this.user = user;
        this.expiresAt = expiresAt;
    }
}
