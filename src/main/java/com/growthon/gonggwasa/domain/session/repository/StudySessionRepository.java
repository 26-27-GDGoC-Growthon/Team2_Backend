package com.growthon.gonggwasa.domain.session.repository;

import com.growthon.gonggwasa.domain.session.entity.StudySession;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudySessionRepository extends JpaRepository<StudySession, Long> {
    Optional<StudySession> findByIdAndUserId(Long id, Long userId);

    Optional<StudySession> findByUserIdAndActiveUserKeyNotNull(Long userId);

    List<StudySession> findByUserIdOrderByStartedAtDesc(Long userId);
}
