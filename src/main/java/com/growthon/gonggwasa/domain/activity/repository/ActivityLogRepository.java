package com.growthon.gonggwasa.domain.activity.repository;

import com.growthon.gonggwasa.domain.activity.entity.ActivityLog;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {
    List<ActivityLog> findBySessionIdOrderByStartedAtAsc(Long sessionId);

    Optional<ActivityLog> findByIdAndSessionId(Long id, Long sessionId);

    Optional<ActivityLog> findByEventId(String eventId);

    List<ActivityLog> findBySessionIdAndStartedAtBefore(Long sessionId, Instant t);

    List<ActivityLog> findBySessionIdAndEndedAtAfter(Long sessionId, Instant t);

    /** 같은 세션에서 [start, end)와 겹치는 기록이 있는지. 수정할 때는 자기 자신(excludeId)을 뺀다. 제외할 id가 없으면 0을 넘긴다. */
    @Query("select count(a) > 0 from ActivityLog a where a.session.id = :sessionId"
            + " and a.startedAt < :end and a.endedAt > :start and a.id <> :excludeId")
    boolean existsOverlap(@Param("sessionId") Long sessionId, @Param("start") Instant start,
                          @Param("end") Instant end, @Param("excludeId") Long excludeId);

    /** [sessionId, 분류, 개수]. 세션의 딴짓 후보·확인 필요 횟수 집계용 */
    @Query("select a.session.id, a.effectiveClassification, count(a) from ActivityLog a"
            + " where a.session.id in :ids group by a.session.id, a.effectiveClassification")
    List<Object[]> countBySessionAndClassification(@Param("ids") Collection<Long> ids);

    /** 사용자의 모든 세션에서 from 이후에 시작한 활동 */
    @Query("select a from ActivityLog a where a.session.user.id = :userId and a.startedAt >= :from")
    List<ActivityLog> findByUserSince(@Param("userId") Long userId, @Param("from") Instant from);

    /** 사용자의 모든 활동 기록 삭제. 공부 세션은 남긴다. */
    @Modifying
    @Query("delete from ActivityLog a where a.session.id in (select s.id from StudySession s where s.user.id = :userId)")
    int deleteAllByUser(@Param("userId") Long userId);
}
