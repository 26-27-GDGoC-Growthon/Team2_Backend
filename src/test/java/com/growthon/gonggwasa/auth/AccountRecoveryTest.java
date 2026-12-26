package com.growthon.gonggwasa.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import com.growthon.gonggwasa.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;

class AccountRecoveryTest extends ApiTestSupport {
    private static final String NEW_PASSWORD = "New-password-12345";

    @Test
    void 닉네임으로_이메일을_찾으면_일부를_가려서_보여준다() throws Exception {
        Account account = signup();

        Result result = post("/api/auth/find-email", null, """
                {"nickname":"%s"}""".formatted(account.nickname()));

        assertEquals(200, result.status(), result.body());
        assertEquals("us***@test.com", result.json("$.emails[0]"));
        assertEquals(1, (int) result.json("$.emails.length()"));
    }

    @Test
    void 메일로_받은_링크로_비밀번호를_한_번만_바꿀_수_있다() throws Exception {
        Account account = signup();
        assertEquals(true, get("/api/auth/recovery-options", null).json("$.mailEnabled"));

        String token = requestToken(account.email());

        assertEquals(204, reset(token).status());
        assertEquals(401, login(account.email(), PASSWORD).status());
        assertEquals(200, login(account.email(), NEW_PASSWORD).status());
        assertEquals(400, reset(token).status());
    }

    @Test
    void 만료된_링크는_쓸_수_없다() throws Exception {
        Account account = signup();
        String token = requestToken(account.email());
        db.update("update password_reset_tokens set expires_at = '2020-01-01 00:00:00'"
                + " where user_id = (select id from users where email = ?)", account.email());

        assertEquals(400, reset(token).status());
        assertEquals(200, login(account.email(), PASSWORD).status());
    }

    @Test
    void 가입하지_않은_이메일도_같은_응답을_주고_메일은_보내지_않는다() throws Exception {
        assertEquals(204, forgot("nobody@test.com").status());

        verify(mailSender, after(300).never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void 요청을_너무_많이_하면_막는다() throws Exception {
        int last = 0;
        for (int i = 0; i < 11; i++) {
            last = forgot("many@test.com").status();
        }

        assertEquals(429, last);
    }

    private Result forgot(String email) throws Exception {
        return post("/api/auth/forgot-password", null, """
                {"email":"%s"}""".formatted(email));
    }

    private Result reset(String token) throws Exception {
        return post("/api/auth/reset-password/token", null, """
                {"token":"%s","newPassword":"%s"}""".formatted(token, NEW_PASSWORD));
    }

    private String requestToken(String email) throws Exception {
        assertEquals(204, forgot(email).status());
        ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, timeout(3000)).send(mail.capture());
        assertEquals(email, mail.getValue().getTo()[0]);
        return mail.getValue().getText().split("reset-password\\?token=")[1].split("\\s")[0];
    }
}
