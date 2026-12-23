package com.growthon.gonggwasa.domain.device.repository;

import com.growthon.gonggwasa.domain.device.entity.DevicePairing;
import com.growthon.gonggwasa.domain.device.type.PairingKind;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DevicePairingRepository extends JpaRepository<DevicePairing, Long> {
    Optional<DevicePairing> findByCodeHash(String codeHash);
    boolean existsByCodeHash(String codeHash);

    /** 아직 쓰지 않았고 만료되지 않은 코드만 사용 처리한다. 반환값 1이면 이 요청이 코드를 차지한 것(동시 요청 중 하나만 성공). */
    @Modifying
    @Query("update DevicePairing p set p.usedAt = :now where p.id = :id and p.usedAt is null and p.expiresAt > :now")
    int claim(@Param("id") Long id, @Param("now") Instant now);

    /** 사용자의 이전 코드(같은 용도의 미사용·만료·사용 완료)를 정리한다. 새 코드를 만들면 이전 코드는 쓸 수 없다. */
    @Modifying
    @Query("delete from DevicePairing p where p.userId = :userId and p.kind = :kind")
    int deleteAllByUserAndKind(@Param("userId") Long userId, @Param("kind") PairingKind kind);
}
