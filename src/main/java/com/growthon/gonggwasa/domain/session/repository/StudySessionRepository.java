package com.growthon.gonggwasa.domain.session.repository;

import com.growthon.gonggwasa.domain.session.entity.StudySession;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudySessionRepository extends JpaRepository<StudySession, Long> {
    Optional<StudySession> findByIdAndUserId(Long id, Long userId);

    Optional<StudySession> findByUserIdAndActiveUserKeyNotNull(Long userId);

    List<StudySession> findByUserIdOrderByStartedAtDesc(Long userId);
    List<StudySession> findByUserIdAndStartedAtGreaterThanEqual(Long userId, Instant from);

    /** 보관 기간을 months개월로 정한 사용자의, cutoff 전에 끝난 세션 삭제. 휴식·활동 기록도 DB에서 함께 삭제된다. */
    @Modifying
    @Query("delete from StudySession s where s.endedAt is not null and s.endedAt < :cutoff and s.user.id in"
            + " (select n.userId from NotificationSettings n where n.retentionMonths = :months)")
    int purgeEndedBefore(@Param("cutoff") Instant cutoff, @Param("months") int months);
}
