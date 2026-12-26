package com.growthon.gonggwasa.domain.oauth.client;

import java.time.Duration;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/** 인가 코드로 토큰을 받고, 그 토큰으로 사용자 정보를 읽는 공통 과정 */
@Component
public class OAuthHttpClient {
    private static final ParameterizedTypeReference<Map<String, Object>> JSON = new ParameterizedTypeReference<>() {};

    private final RestClient http;

    public OAuthHttpClient() {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(8));
        this.http = RestClient.builder().requestFactory(factory).build();
    }

    public Map<String, Object> fetchUserInfo(String tokenUrl, String userinfoUrl, String clientId, String clientSecret,
                                             String code, String redirectUri) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("client_id", clientId);
        if (!clientSecret.isBlank()) {
            form.add("client_secret", clientSecret);
        }
        form.add("redirect_uri", redirectUri);
        Map<String, Object> token = http.post().uri(tokenUrl)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(JSON);
        if (token == null || !(token.get("access_token") instanceof String accessToken)) {
            throw new IllegalStateException("토큰 응답에 access_token이 없습니다.");
        }
        Map<String, Object> userInfo = http.get().uri(userinfoUrl)
                .headers(h -> h.setBearerAuth(accessToken)).retrieve().body(JSON);
        if (userInfo == null) {
            throw new IllegalStateException("사용자 정보 응답이 비어 있습니다.");
        }
        return userInfo;
    }
}
