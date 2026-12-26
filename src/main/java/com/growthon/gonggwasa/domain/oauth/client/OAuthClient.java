package com.growthon.gonggwasa.domain.oauth.client;

import com.growthon.gonggwasa.domain.oauth.type.OAuthProvider;

/** 소셜 로그인 제공자 하나와의 통신 */
public interface OAuthClient {
    OAuthProvider provider();

    /** 키가 설정된 제공자만 켜진다. */
    boolean enabled();

    String authorizeUrl(String redirectUri, String state);

    /** 인가 코드를 토큰으로 바꾸고 사용자 정보를 읽는다. 실패하면 예외를 던진다. */
    OAuthProfile fetchProfile(String code, String redirectUri);
}
