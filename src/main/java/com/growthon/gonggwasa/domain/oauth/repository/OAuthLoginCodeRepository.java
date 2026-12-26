package com.growthon.gonggwasa.domain.oauth.repository;

import com.growthon.gonggwasa.domain.oauth.entity.OAuthLoginCode;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OAuthLoginCodeRepository extends JpaRepository<OAuthLoginCode, Long> {
    Optional<OAuthLoginCode> findByCodeHash(String codeHash);

    /** 아직 안 쓴 유효한 코드만 사용 처리한다. 동시에 두 번 요청해도 한 번만 성공한다. */
    @Modifying
    @Query("update OAuthLoginCode c set c.usedAt = :now where c.id = :id and c.usedAt is null and c.expiresAt > :now")
    int consume(@Param("id") Long id, @Param("now") Instant now);
}
