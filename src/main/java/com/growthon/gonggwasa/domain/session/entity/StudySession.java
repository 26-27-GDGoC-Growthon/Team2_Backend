package com.growthon.gonggwasa.domain.session.entity;

import com.growthon.gonggwasa.domain.session.type.SessionStatus;
import com.growthon.gonggwasa.domain.session.type.StudyType;
import com.growthon.gonggwasa.domain.user.entity.User;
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
import jakarta.persistence.Version;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "study_sessions")
@Getter
@NoArgsConstructor
public class StudySession {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 사용자가 탈퇴하면 DB에서 세션도 함께 삭제된다.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private String goal;

    @Enumerated(EnumType.STRING)
    @Column(name = "study_type", nullable = false)
    private StudyType studyType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SessionStatus status;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    /** 공부 소감(사용자가 직접 적는 메모) */
    @Column(length = 1000)
    private String memo;

    /** 진행 중에는 userId와 같고 종료되면 null. unique라서 사용자당 진행 중인 세션은 1개만 가능하다. */
    @Column(name = "active_user_key", unique = true)
    private Long activeUserKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Long version;

    public StudySession(User user, String goal, StudyType studyType, Instant now) {
        this.user = user;
        this.goal = goal;
        this.studyType = studyType;
        this.status = SessionStatus.RUNNING;
        this.startedAt = now;
        this.activeUserKey = user.getId();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void edit(String goal, StudyType studyType, String memo, Instant now) {
        if (goal != null) this.goal = goal;
        if (studyType != null) this.studyType = studyType;
        if (memo != null) this.memo = memo.isBlank() ? null : memo;
        this.updatedAt = now;
    }

    /** 시작 시각을 지금으로 다시 맞춘다("공부를 시작합니다" 화면이 끝난 뒤부터 진짜 시작하도록). */
    public void restartAt(Instant now) {
        this.startedAt = now;
        this.updatedAt = now;
    }

    public boolean isActive() {
        return status != SessionStatus.COMPLETED;
    }

    public void markPaused(Instant now) {
        this.status = SessionStatus.PAUSED;
        this.updatedAt = now;
    }

    public void markResumed(Instant now) {
        this.status = SessionStatus.RUNNING;
        this.updatedAt = now;
    }

    public void markCompleted(Instant now) {
        this.status = SessionStatus.COMPLETED;
        this.endedAt = now;
        this.activeUserKey = null;
        this.updatedAt = now;
    }
}
