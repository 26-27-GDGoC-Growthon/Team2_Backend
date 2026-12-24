package com.growthon.gonggwasa.domain.notification.entity;

import com.growthon.gonggwasa.domain.notification.type.NotificationType;
import com.growthon.gonggwasa.domain.session.entity.StudySession;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

/** 딴짓 알림 이력. 알림 발생 횟수는 딴짓 발생 횟수와 별개의 값이다. */
@Entity
@Table(name = "notification_events")
@Getter
@NoArgsConstructor
public class NotificationEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 64)
    private String eventId;

    // 세션이 삭제되면 DB에서 알림 이력도 함께 삭제된다.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "session_id", nullable = false)
    private StudySession session;

    @Column(name = "activity_id")
    private Long activityId;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false)
    private NotificationType type;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "responded_at")
    private Instant respondedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public NotificationEvent(String eventId, StudySession session, Long activityId, NotificationType type,
                             Instant occurredAt, Instant now) {
        this.eventId = eventId;
        this.session = session;
        this.activityId = activityId;
        this.type = type;
        this.occurredAt = occurredAt;
        this.createdAt = now;
    }

    public void respond(Instant at) {
        if (respondedAt == null) {
            respondedAt = at;
        }
    }
}
