package com.growthon.gonggwasa.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.when;

import com.growthon.gonggwasa.ApiTestSupport;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

class OAuthLoginTest extends ApiTestSupport {
    private static final String CALLBACK = "http://localhost:5173/oauth/callback?";

    @Test
    void 구글로_로그인하면_계정이_만들어지고_다시_로그인하면_같은_계정이다() throws Exception {
        google("g-1", "google1@test.com", true);

        String token = exchange(codeOf(loginWith("google"))).json("$.accessToken");
        Result me = get("/api/users/me", token);
        assertEquals("google1@test.com", me.json("$.email"));
        assertEquals("홍길동", me.json("$.nickname"));
        assertEquals("https://img.test/a.png", me.json("$.avatarUrl"));

        String again = exchange(codeOf(loginWith("google"))).json("$.accessToken");
        assertEquals((int) me.json("$.id"), (int) get("/api/users/me", again).json("$.id"));
    }

    @Test
    void 이메일이_없는_카카오_계정도_로그인할_수_있다() throws Exception {
        when(oauthHttp.fetchUserInfo(contains("kakao"), any(), any(), any(), any(), any())).thenReturn(Map.of(
                "id", 777L, "kakao_account", Map.of("profile", Map.of(
                        "nickname", "카카오 유저", "is_default_image", true, "profile_image_url", "https://img.test/d.png"))));

        Result me = get("/api/users/me", exchange(codeOf(loginWith("kakao"))).json("$.accessToken"));

        assertEquals("kakao-777@social.invalid", me.json("$.email"));
        assertEquals("카카오유저", me.json("$.nickname"));
        assertNull(me.json("$.avatarUrl"));
        // 실제로 없는 주소는 이메일 찾기에 나오지 않는다.
        assertEquals(0, (int) post("/api/auth/find-email", null, """
                {"nickname":"카카오유저"}""").json("$.emails.length()"));
    }

    @Test
    void 이미_이메일로_가입한_주소면_계정을_합치지_않는다() throws Exception {
        google("g-2", signup().email(), true);

        assertEquals(CALLBACK + "error=OAUTH_EMAIL_IN_USE", loginWith("google"));
    }

    @Test
    void 일회용_코드는_한_번만_쓸_수_있다() throws Exception {
        google("g-3", "google3@test.com", true);
        String code = codeOf(loginWith("google"));

        assertEquals(200, exchange(code).status());
        assertEquals(400, exchange(code).status());
    }

    @Test
    void 다른_브라우저에서_시작한_로그인이나_취소는_거절한다() throws Exception {
        google("g-4", "google4@test.com", true);

        assertEquals(CALLBACK + "error=OAUTH_FAILED", callback("google", "code=abc&state=x", new Cookie("gg_oauth_state", "google:y")));
        assertEquals(CALLBACK + "error=OAUTH_FAILED", callback("google", "code=abc&state=x", new Cookie("other", "z")));
        assertEquals(CALLBACK + "error=OAUTH_CANCELLED", callback("google", "error=access_denied", new Cookie("other", "z")));
    }

    @Test
    void 켜진_제공자만_알려준다() throws Exception {
        Result result = get("/api/auth/oauth/providers", null);

        assertEquals(2, (int) result.json("$.length()"));
        assertEquals(404, get("/api/auth/oauth/naver/start", null).status());
    }

    private void google(String id, String email, boolean verified) {
        when(oauthHttp.fetchUserInfo(contains("google"), any(), any(), any(), any(), any())).thenReturn(Map.of(
                "sub", id, "email", email, "email_verified", verified, "name", "홍길동",
                "picture", "https://img.test/a.png"));
    }

    /** start에서 받은 state 쿠키로 callback까지 진행하고, 웹으로 돌아가는 주소를 돌려준다. */
    private String loginWith(String provider) throws Exception {
        var start = mvc.perform(MockMvcRequestBuilders.get("/api/auth/oauth/" + provider + "/start")).andReturn().getResponse();
        assertEquals(302, start.getStatus());
        Cookie cookie = start.getCookie("gg_oauth_state");
        assertTrue(cookie.isHttpOnly());
        String state = cookie.getValue().split(":")[1];
        assertTrue(start.getRedirectedUrl().contains("state=" + state));
        return callback(provider, "code=abc&state=" + state, cookie);
    }

    private String callback(String provider, String query, Cookie cookie) throws Exception {
        var response = mvc.perform(MockMvcRequestBuilders.get("/api/auth/oauth/" + provider + "/callback?" + query).cookie(cookie))
                .andReturn().getResponse();
        assertEquals(302, response.getStatus());
        return response.getRedirectedUrl();
    }

    private static String codeOf(String redirect) {
        assertTrue(redirect.startsWith(CALLBACK + "code="), redirect);
        return redirect.substring((CALLBACK + "code=").length());
    }

    private Result exchange(String code) throws Exception {
        return post("/api/auth/oauth/exchange", null, """
                {"code":"%s"}""".formatted(code));
    }
}
