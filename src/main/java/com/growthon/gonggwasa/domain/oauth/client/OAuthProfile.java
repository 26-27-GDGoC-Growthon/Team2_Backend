package com.growthon.gonggwasa.domain.oauth.client;

/** 제공자에게서 받은 사용자 정보. emailVerified가 true일 때만 이메일을 믿는다. */
public record OAuthProfile(
        String providerUserId,
        String email,
        boolean emailVerified,
        String nickname,
        String pictureUrl
) {
}
