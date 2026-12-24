package com.growthon.gonggwasa.domain.oauth.client;

import com.growthon.gonggwasa.domain.oauth.type.OAuthProvider;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class GoogleOAuthClient implements OAuthClient {
    private static final String AUTHORIZE_URL = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String USERINFO_URL = "https://openidconnect.googleapis.com/v1/userinfo";

    private final OAuthHttpClient http;
    private final String clientId;
    private final String clientSecret;

    public GoogleOAuthClient(OAuthHttpClient http,
                             @Value("${app.oauth.google.client-id:}") String clientId,
                             @Value("${app.oauth.google.client-secret:}") String clientSecret) {
        this.http = http;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    @Override
    public OAuthProvider provider() {
        return OAuthProvider.GOOGLE;
    }

    @Override
    public boolean enabled() {
        return !clientId.isBlank() && !clientSecret.isBlank();
    }

    @Override
    public String authorizeUrl(String redirectUri, String state) {
        return UriComponentsBuilder.fromUriString(AUTHORIZE_URL)
                .queryParam("client_id", clientId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("response_type", "code")
                .queryParam("scope", "openid email profile")
                .queryParam("state", state)
                .queryParam("prompt", "select_account")
                .encode().build().toUriString();
    }

    @Override
    public OAuthProfile fetchProfile(String code, String redirectUri) {
        return toProfile(http.fetchUserInfo(TOKEN_URL, USERINFO_URL, clientId, clientSecret, code, redirectUri));
    }

    static OAuthProfile toProfile(Map<String, Object> me) {
        if (me.get("sub") == null) {
            throw new IllegalStateException("Google 사용자 정보에 sub가 없습니다.");
        }
        return new OAuthProfile(
                String.valueOf(me.get("sub")),
                (String) me.get("email"),
                Boolean.TRUE.equals(me.get("email_verified")),
                (String) me.get("name"),
                (String) me.get("picture"));
    }
}
