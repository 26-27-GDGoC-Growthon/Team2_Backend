package com.growthon.gonggwasa.domain.activity.entity;

import com.growthon.gonggwasa.domain.activity.type.Classification;
import com.growthon.gonggwasa.domain.activity.type.ClassificationSource;
import com.growthon.gonggwasa.domain.session.entity.StudySession;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "activity_logs", indexes = @Index(name = "idx_activity_session_started", columnList = "session_id, started_at"))
@Getter
@NoArgsConstructor
public class ActivityLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 기기가 정한 이벤트 id. 같은 이벤트를 다시 보내도 한 번만 저장하려고 unique로 둔다. */
    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    // 세션이 삭제되면 DB에서 활동 기록도 함께 삭제된다.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "session_id", nullable = false)
    private StudySession session;

    /** 기기 토큰으로 보낸 기록이면 그 기기의 id, 사용자 토큰으로 보냈으면 null */
    @Column(name = "device_id")
    private Long deviceId;

    @Column(name = "app_id", nullable = false)
    private String appId;

    @Column(name = "app_name", nullable = false)
    private String appName;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "ended_at", nullable = false)
    private Instant endedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "auto_classification", nullable = false)
    private Classification autoClassification;

    @Enumerated(EnumType.STRING)
    @Column(name = "user_classification")
    private Classification userClassification;

    /** 사용자 수정이 있으면 그 값, 없으면 자동 분류. 집계는 이 값을 기준으로 한다. */
    @Enumerated(EnumType.STRING)
    @Column(name = "effective_classification", nullable = false)
    private Classification effectiveClassification;

    @Enumerated(EnumType.STRING)
    @Column(name = "classification_source", nullable = false)
    private ClassificationSource classificationSource;

    @Column(name = "classification_reason")
    private String classificationReason;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    /** 이 딴짓 후보가 속한 딴짓 구간(없을 수 있다). 활동 자체의 시각·분류는 구간과 무관하다. */
    @Column(name = "episode_id")
    private Long episodeId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    public ActivityLog(String eventId, StudySession session, Long deviceId, String appId, String appName,
                       Instant startedAt, Instant endedAt, Classification auto, Instant now) {
        this.eventId = eventId;
        this.session = session;
        this.deviceId = deviceId;
        this.appId = appId;
        this.appName = appName;
        this.startedAt = startedAt;
        this.endedAt = endedAt;
        this.autoClassification = auto;
        this.effectiveClassification = auto;
        this.classificationSource = ClassificationSource.AUTO;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void linkEpisode(Long episodeId) {
        this.episodeId = episodeId;
    }

    /** 공부 시작 시각을 다시 맞췄을 때, 새 시작 시각 앞으로 삐져나온 부분을 잘라낸다. */
    public void trimStart(Instant t, Instant now) {
        if (t.isAfter(startedAt)) {
            startedAt = t;
            updatedAt = now;
        }
    }

    /** 공부가 끝난 시각 뒤로 삐져나온 부분을 잘라낸다. */
    public void trimEnd(Instant t, Instant now) {
        if (t.isBefore(endedAt)) {
            endedAt = t;
            updatedAt = now;
        }
    }

    public long durationSeconds() {
        return Duration.between(startedAt, endedAt).toSeconds();
    }

    /** 사용자 수정이 자동 분류보다 우선한다. autoClassification은 덮어쓰지 않는다. */
    public void applyUserEdit(Classification c, String reason, Instant start, Instant end, Instant now) {
        if (c != null) {
            this.userClassification = c;
            this.effectiveClassification = c;
            this.classificationSource = ClassificationSource.USER;
            this.confirmedAt = now;
        }
        if (reason != null) this.classificationReason = reason;
        if (start != null) this.startedAt = start;
        if (end != null) this.endedAt = end;
        this.updatedAt = now;
    }

    /** 이전 활동 종료 후 5초 이내에 시작했는지 판단한다. */
    public boolean isContinuousWith(ActivityLog previous) {
        return !startedAt.isAfter(previous.getEndedAt().plusSeconds(5));
    }
}
