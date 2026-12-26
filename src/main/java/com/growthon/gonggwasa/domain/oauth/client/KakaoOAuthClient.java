package com.growthon.gonggwasa.domain.oauth.client;

import com.growthon.gonggwasa.domain.oauth.type.OAuthProvider;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class KakaoOAuthClient implements OAuthClient {
    private static final String AUTHORIZE_URL = "https://kauth.kakao.com/oauth/authorize";
    private static final String TOKEN_URL = "https://kauth.kakao.com/oauth/token";
    private static final String USERINFO_URL = "https://kapi.kakao.com/v2/user/me";
    /** 콘솔의 동의항목에 없는 값을 요청하면 로그인 전체가 실패한다. 이메일은 비즈 앱 설정이 필요해 뺐다. */
    private static final String SCOPE = "profile_nickname,profile_image";

    private final OAuthHttpClient http;
    private final String clientId;
    private final String clientSecret;

    public KakaoOAuthClient(OAuthHttpClient http,
                             @Value("${app.oauth.kakao.client-id:}") String clientId,
                             @Value("${app.oauth.kakao.client-secret:}") String clientSecret) {
        this.http = http;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    @Override
    public OAuthProvider provider() {
        return OAuthProvider.KAKAO;
    }

    /** client-secret은 카카오 콘솔에서 켠 경우에만 필요하다. */
    @Override
    public boolean enabled() {
        return !clientId.isBlank();
    }

    @Override
    public String authorizeUrl(String redirectUri, String state) {
        return UriComponentsBuilder.fromUriString(AUTHORIZE_URL)
                .queryParam("client_id", clientId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("response_type", "code")
                .queryParam("state", state)
                .queryParam("scope", SCOPE)
                .encode().build().toUriString();
    }

    @Override
    public OAuthProfile fetchProfile(String code, String redirectUri) {
        return toProfile(http.fetchUserInfo(TOKEN_URL, USERINFO_URL, clientId, clientSecret, code, redirectUri));
    }

    static OAuthProfile toProfile(Map<String, Object> me) {
        if (me.get("id") == null) {
            throw new IllegalStateException("카카오 사용자 정보에 id가 없습니다.");
        }
        Map<?, ?> account = me.get("kakao_account") instanceof Map<?, ?> m ? m : Map.of();
        Map<?, ?> profile = account.get("profile") instanceof Map<?, ?> m ? m : Map.of();
        boolean verified = Boolean.TRUE.equals(account.get("is_email_valid"))
                && Boolean.TRUE.equals(account.get("is_email_verified"));
        // 카카오 기본 이미지는 사용자가 고른 사진이 아니므로 쓰지 않는다.
        String picture = Boolean.TRUE.equals(profile.get("is_default_image"))
                ? null : (String) profile.get("profile_image_url");
        return new OAuthProfile(
                String.valueOf(me.get("id")),
                (String) account.get("email"),
                verified,
                (String) profile.get("nickname"),
                picture);
    }
}
