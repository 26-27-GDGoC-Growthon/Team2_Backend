package com.growthon.gonggwasa.domain.session.repository;

import com.growthon.gonggwasa.domain.session.entity.StudyBreak;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyBreakRepository extends JpaRepository<StudyBreak, Long> {
    List<StudyBreak> findBySessionId(Long sessionId);

    Optional<StudyBreak> findFirstBySessionIdAndEndedAtIsNull(Long sessionId);
}
