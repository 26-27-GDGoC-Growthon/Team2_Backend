package com.growthon.gonggwasa.domain.episode.entity;

import com.growthon.gonggwasa.domain.episode.type.EpisodeStatus;
import com.growthon.gonggwasa.domain.session.entity.StudySession;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "distraction_episodes", uniqueConstraints = @UniqueConstraint(name = "uk_episode_key", columnNames = {"session_id", "client_key"}))
@Getter
@NoArgsConstructor
public class DistractionEpisode {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "session_id", nullable = false)
    private Long sessionId;
    /** 공부 세션을 지우면 DB에서 함께 삭제되도록 외래 키만 건다. 값은 sessionId로 읽고 쓴다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "session_id", nullable = false, insertable = false, updatable = false)
    @Getter(AccessLevel.NONE)
    private StudySession session;
    /** Helper가 정하는 흐름 키(같은 키로 다시 보내도 중복 생성되지 않는다). */
    @Column(name = "client_key", nullable = false, length = 64)
    private String clientKey;
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    private EpisodeStatus status = EpisodeStatus.ACTIVE;
    @Column(name = "first_alerted_at")
    private Instant firstAlertedAt;
    @Column(name = "last_alerted_at")
    private Instant lastAlertedAt;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @Version
    private Long version;

    public DistractionEpisode(Long sessionId, String clientKey, Instant now) {
        this.sessionId = sessionId;
        this.clientKey = clientKey;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** Helper가 보낸 상태를 반영한다. 순서가 바뀌어 도착해도 뒤로 가지 않도록(끝난 흐름은 되살리지 않고, 알림 시각은 더 늦은 값만) 적용한다. */
    public void applyState(EpisodeStatus st, Instant first, Instant last, Instant now) {
        if (st != null && status != EpisodeStatus.COMPLETED) status = st;
        if (first != null && firstAlertedAt == null) firstAlertedAt = first;
        if (last != null && (lastAlertedAt == null || last.isAfter(lastAlertedAt))) lastAlertedAt = last;
        updatedAt = now;
    }
}
