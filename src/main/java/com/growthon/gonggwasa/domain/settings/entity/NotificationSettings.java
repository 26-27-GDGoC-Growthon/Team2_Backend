package com.growthon.gonggwasa.domain.settings.entity;

import com.growthon.gonggwasa.domain.user.entity.User;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "notification_settings")
@Getter
@NoArgsConstructor
public class NotificationSettings {
    public static final boolean DEFAULT_ENABLED = true;
    public static final int DEFAULT_FIRST_ALERT_SECONDS = 30;
    public static final int DEFAULT_REPEAT_ALERT_SECONDS = 300;
    /** 끝난 공부 기록을 보관하는 개월 수. 0이면 계속 보관(기본: 사용자가 고르기 전에는 아무것도 지우지 않는다). */
    public static final int DEFAULT_RETENTION_MONTHS = 0;
    public static final java.util.Set<Integer> RETENTION_CHOICES = java.util.Set.of(0, 3, 6, 12, 24);

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;
    /** 사용자가 탈퇴하면 DB에서 함께 삭제되도록 외래 키만 건다. 값은 userId로 읽고 쓴다. */
    @OneToOne(fetch = FetchType.LAZY)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "user_id", nullable = false, insertable = false, updatable = false)
    @Getter(AccessLevel.NONE)
    private User user;
    @Column(nullable = false)
    private boolean enabled;
    @Column(name = "first_alert_seconds", nullable = false)
    private int firstAlertSeconds;
    @Column(name = "repeat_alert_seconds", nullable = false)
    private int repeatAlertSeconds;
    @Column(name = "retention_months", nullable = false)
    private int retentionMonths;
    /** 교육 콘텐츠 판단 동의: 켜져 있을 때만 Helper가 지정한 사이트의 페이지 제목을 읽어 AI 판단에 보낸다(기본 꺼짐). */
    @Column(name = "content_check_consent", nullable = false)
    private boolean contentCheckConsent;
    @Column(name = "content_check_consent_at")
    private Instant contentCheckConsentAt;
    /** 프로그램 이름 AI 판단 동의: 켜져 있을 때만 Helper가 프로그램 이름을 AI 판단에 보낸다(기본 꺼짐). */
    @Column(name = "program_check_consent", nullable = false)
    private boolean programCheckConsent;
    @Column(name = "program_check_consent_at")
    private Instant programCheckConsentAt;
    /** 소셜 로그인으로 새로 만들어진 계정: AI 판단 동의 화면을 아직 거치지 않았다(답하면 false). */
    @Column(name = "consent_pending", nullable = false)
    private boolean consentPending;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public NotificationSettings(Long userId, Instant now) {
        this.userId = userId;
        this.enabled = DEFAULT_ENABLED;
        this.firstAlertSeconds = DEFAULT_FIRST_ALERT_SECONDS;
        this.repeatAlertSeconds = DEFAULT_REPEAT_ALERT_SECONDS;
        this.retentionMonths = DEFAULT_RETENTION_MONTHS;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** 동의 여부를 바꾼다. 동의한 시각을 남기고, 철회하면 지운다. */
    public void changeContentCheckConsent(boolean consent, Instant now) {
        if (consent == this.contentCheckConsent) return;
        this.contentCheckConsent = consent;
        this.contentCheckConsentAt = consent ? now : null;
        this.updatedAt = now;
    }

    public void markConsentPending() { this.consentPending = true; }

    /** 동의 화면에 답했다(동의하든 안 하든). */
    public void answerConsent(Instant now) {
        if (!consentPending) return;
        this.consentPending = false;
        this.updatedAt = now;
    }

    /** 제목 판단은 이름 판단 동의가 있어야 쓸 수 있다: 이름 판단 동의가 없으면 제목 판단 동의도 끈다. */
    public void normalizeConsent(Instant now) {
        if (!programCheckConsent && contentCheckConsent) changeContentCheckConsent(false, now);
    }

    public void changeProgramCheckConsent(boolean consent, Instant now) {
        if (consent == this.programCheckConsent) return;
        this.programCheckConsent = consent;
        this.programCheckConsentAt = consent ? now : null;
        this.updatedAt = now;
    }

    public void update(Boolean enabled, Integer first, Integer repeat, Integer retention, Instant now) {
        if (retention != null) this.retentionMonths = retention;
        if (enabled != null) this.enabled = enabled;
        if (first != null) this.firstAlertSeconds = first;
        if (repeat != null) this.repeatAlertSeconds = repeat;
        this.updatedAt = now;
    }
}
