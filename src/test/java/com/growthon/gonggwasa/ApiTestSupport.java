package com.growthon.gonggwasa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.jayway.jsonpath.JsonPath;
import com.growthon.gonggwasa.domain.content.service.ContentJudge;
import com.growthon.gonggwasa.domain.oauth.client.OAuthHttpClient;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** API 테스트의 공통 준비. 외부로 나가는 메일, 소셜 로그인, AI 호출은 가짜로 바꾼다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class ApiTestSupport {
    protected static final String PASSWORD = "Abcdefgh12345678!";
    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected JdbcTemplate db;
    @MockitoBean
    protected JavaMailSender mailSender;
    @MockitoBean
    protected OAuthHttpClient oauthHttp;
    @MockitoBean
    protected ContentJudge judge;

    /** 시도 횟수 제한이 테스트끼리 섞이지 않도록 테스트마다 다른 주소를 쓴다. */
    protected final String clientIp = "10.0." + SEQUENCE.get() / 250 + "." + (SEQUENCE.incrementAndGet() % 250 + 1);

    protected record Result(int status, String body) {
        public <T> T json(String path) {
            return JsonPath.read(body, path);
        }
    }

    protected record Account(String email, String nickname, String token) {
    }

    protected Result call(HttpMethod method, String url, String token, String body) throws Exception {
        MockHttpServletRequestBuilder builder = request(method, url).with(r -> {
            r.setRemoteAddr(clientIp);
            return r;
        });
        if (token != null) {
            builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        var response = mvc.perform(builder).andReturn().getResponse();
        return new Result(response.getStatus(), response.getContentAsString(StandardCharsets.UTF_8));
    }

    protected Result get(String url, String token) throws Exception {
        return call(HttpMethod.GET, url, token, null);
    }

    protected Result post(String url, String token, String body) throws Exception {
        return call(HttpMethod.POST, url, token, body);
    }

    protected Result put(String url, String token, String body) throws Exception {
        return call(HttpMethod.PUT, url, token, body);
    }

    protected Result patch(String url, String token, String body) throws Exception {
        return call(HttpMethod.PATCH, url, token, body);
    }

    protected Result delete(String url, String token) throws Exception {
        return call(HttpMethod.DELETE, url, token, null);
    }

    protected Result login(String email, String password) throws Exception {
        return post("/api/auth/login", null, """
                {"email":"%s","password":"%s"}""".formatted(email, password));
    }

    protected Account signup() throws Exception {
        int n = SEQUENCE.incrementAndGet();
        String email = "user" + n + "@test.com";
        String nickname = "tester" + n;
        Result result = post("/api/auth/signup", null, """
                {"email":"%s","password":"%s","nickname":"%s"}""".formatted(email, PASSWORD, nickname));
        assertEquals(201, result.status(), result.body());
        return new Account(email, nickname, result.json("$.accessToken"));
    }

    protected int startSession(String token) throws Exception {
        Result result = post("/api/study-sessions", token, """
                {"goal":"자바 공부","studyType":"PROGRAMMING"}""");
        assertEquals(201, result.status(), result.body());
        return result.json("$.id");
    }

    /** kind가 PHONE이면 휴대폰, 아니면 PC Helper를 연결한다. */
    protected Result pair(String token, String kind) throws Exception {
        String code = post("/api/device-pairings?kind=" + kind, token, null).json("$.code");
        Result result = confirmPairing(code, kind.equals("PHONE") ? "IOS" : "MACOS");
        assertEquals(201, result.status(), result.body());
        return result;
    }

    protected Result confirmPairing(String code, String platform) throws Exception {
        return post("/api/device-pairings/confirm", null, """
                {"code":"%s","deviceName":"내 기기","platform":"%s"}""".formatted(code, platform));
    }

    protected int count(String table, String column, int id) {
        return db.queryForObject("select count(*) from " + table + " where " + column + " = ?", Integer.class, id);
    }
}
