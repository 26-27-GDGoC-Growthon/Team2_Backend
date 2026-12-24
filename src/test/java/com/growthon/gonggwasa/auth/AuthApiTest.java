package com.growthon.gonggwasa.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.growthon.gonggwasa.ApiTestSupport;
import org.junit.jupiter.api.Test;

class AuthApiTest extends ApiTestSupport {

    @Test
    void 가입하고_로그인하면_내_정보를_볼_수_있다() throws Exception {
        Account account = signup();

        Result login = login(account.email(), PASSWORD);
        Result me = get("/api/users/me", login.json("$.accessToken"));

        assertEquals(200, me.status(), me.body());
        assertEquals(account.email(), me.json("$.email"));
        assertEquals(account.nickname(), me.json("$.nickname"));
        assertEquals(204, post("/api/auth/logout", account.token(), null).status());
    }

    @Test
    void 같은_이메일로는_다시_가입할_수_없다() throws Exception {
        Account account = signup();

        Result result = post("/api/auth/signup", null, """
                {"email":"%s","password":"%s","nickname":"other"}""".formatted(account.email(), PASSWORD));

        assertEquals(409, result.status());
    }

    @Test
    void 비밀번호가_틀리거나_토큰이_없으면_401() throws Exception {
        Account account = signup();

        assertEquals(401, login(account.email(), "Wrong-password-123").status());
        assertEquals(401, get("/api/users/me", null).status());
        assertEquals(401, get("/api/users/me", "not-a-token").status());
    }

    @Test
    void 가입할_때_고른_AI_판단_동의가_저장된다() throws Exception {
        Result both = post("/api/auth/signup", null, """
                {"email":"consent@test.com","password":"%s","nickname":"consent",
                 "programCheckConsent":true,"contentCheckConsent":true}""".formatted(PASSWORD));
        Result titleOnly = post("/api/auth/signup", null, """
                {"email":"consent2@test.com","password":"%s","nickname":"consent2",
                 "contentCheckConsent":true}""".formatted(PASSWORD));

        Result settings = get("/api/settings/notifications", both.json("$.accessToken"));
        assertEquals(true, settings.json("$.programCheckConsent"));
        assertEquals(true, settings.json("$.contentCheckConsent"));
        assertEquals(false, get("/api/settings/notifications", titleOnly.json("$.accessToken"))
                .json("$.contentCheckConsent"));
    }
}
