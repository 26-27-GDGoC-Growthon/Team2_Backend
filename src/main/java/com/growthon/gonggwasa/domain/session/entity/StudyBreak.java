package com.growthon.gonggwasa.domain.session.entity;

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

@Entity
@Table(name = "study_breaks")
@Getter
@NoArgsConstructor
public class StudyBreak {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    @JoinColumn(name = "session_id", nullable = false)
    private StudySession session;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    /** 진행 중인 휴식은 null */
    @Column(name = "ended_at")
    private Instant endedAt;

    public StudyBreak(StudySession session, Instant startedAt) {
        this.session = session;
        this.startedAt = startedAt;
    }

    public void end(Instant at) {
        this.endedAt = at;
    }
}

