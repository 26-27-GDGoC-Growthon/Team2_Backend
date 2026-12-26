package com.growthon.gonggwasa.domain.device.repository;

import com.growthon.gonggwasa.domain.device.entity.DeviceLinkRequest;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeviceLinkRepository extends JpaRepository<DeviceLinkRequest, Long> {
    Optional<DeviceLinkRequest> findByRequestId(String requestId);

    /** 아직 승인 전인 유효한 요청만 승인한다(동시에 두 번 눌러도 한 번만). */
    @Modifying
    @Query("update DeviceLinkRequest r set r.status = APPROVED, r.userId = :userId "
            + "where r.requestId = :rid and r.status = PENDING and r.expiresAt > :now")
    int approve(@Param("rid") String requestId, @Param("userId") Long userId, @Param("now") Instant now);

    @Modifying
    @Query("update DeviceLinkRequest r set r.status = DENIED where r.requestId = :rid and r.status = PENDING")
    int deny(@Param("rid") String requestId);

    /** 승인된 요청을 한 번만 소진한다(기기 토큰을 두 번 발급하지 않는다). */
    @Modifying
    @Query("update DeviceLinkRequest r set r.status = CONSUMED where r.requestId = :rid and r.status = APPROVED and r.expiresAt > :now")
    int consume(@Param("rid") String requestId, @Param("now") Instant now);

    @Modifying
    @Query("delete from DeviceLinkRequest r where r.expiresAt < :before")
    int deleteExpiredBefore(@Param("before") Instant before);
}
