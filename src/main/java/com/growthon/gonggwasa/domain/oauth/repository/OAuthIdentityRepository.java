package com.growthon.gonggwasa.domain.oauth.repository;

import com.growthon.gonggwasa.domain.oauth.entity.OAuthIdentity;
import com.growthon.gonggwasa.domain.oauth.type.OAuthProvider;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OAuthIdentityRepository extends JpaRepository<OAuthIdentity, Long> {
    Optional<OAuthIdentity> findByProviderAndProviderUserId(OAuthProvider provider, String providerUserId);
}
