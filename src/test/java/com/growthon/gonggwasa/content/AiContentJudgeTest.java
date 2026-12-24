package com.growthon.gonggwasa.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import com.growthon.gonggwasa.domain.content.dto.ProgramJudgementResponse;
import com.growthon.gonggwasa.domain.content.service.AiContentJudge;
import com.growthon.gonggwasa.domain.content.type.ContentVerdict;
import com.growthon.gonggwasa.domain.content.type.ProgramVerdict;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** 가짜 서버를 띄워 요청 모양과 답을 읽는 방식을 확인한다. */
class AiContentJudgeTest {
    private HttpServer server;
    private int status = 200;
    private String answer;
    private String sentKey;
    private String sentBody;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/messages", exchange -> {
            sentKey = exchange.getRequestHeaders().getFirst("x-api-key");
            sentBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] body = JsonMapper.shared().writeValueAsBytes(Map.of(
                    "content", List.of(Map.of("type", "text", "text", answer))));
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void 프로그램과_사이트_답을_읽는다() {
        answer = "{\"verdict\": \"DISTRACTION\"}";
        assertEquals(ProgramVerdict.DISTRACTION, judge("key").judgeProgram("PROGRAMMING", "Steam", false).verdict());
        assertEquals("key", sentKey);
        assertTrue(sentBody.contains("test-model") && sentBody.contains("<name>Steam</name>"));

        answer = "{\"verdict\": \"AMBIGUOUS\", \"fallback\": \"DISTRACTION\"}";
        ProgramJudgementResponse site = judge("key").judgeProgram("PROGRAMMING", "youtube.com", true);
        assertEquals(ProgramVerdict.AMBIGUOUS, site.verdict());
        assertEquals(ProgramVerdict.DISTRACTION, site.fallback());

        // 일반 프로그램은 애매하다고 답해도 공부로 본다.
        ProgramJudgementResponse app = judge("key").judgeProgram("PROGRAMMING", "Slack", false);
        assertEquals(ProgramVerdict.STUDY, app.verdict());
        assertNull(app.fallback());
    }

    @Test
    void 제목_답을_읽는다() {
        answer = "{\"educational\": true}";
        assertEquals(ContentVerdict.EDUCATIONAL, title("key"));
        answer = "{\"educational\": false}";
        assertEquals(ContentVerdict.NOT_EDUCATIONAL, title("key"));
    }

    @Test
    void 키가_없거나_오류거나_모르는_답이면_UNKNOWN() {
        answer = "{\"educational\": true}";
        assertEquals(ContentVerdict.UNKNOWN, title(""));
        assertNull(sentBody);

        status = 500;
        assertEquals(ContentVerdict.UNKNOWN, title("key"));

        status = 200;
        answer = "잘 모르겠어요";
        assertEquals(ContentVerdict.UNKNOWN, title("key"));
    }

    private ContentVerdict title(String key) {
        return judge(key).judgeTitle("자바 공부", "PROGRAMMING", "YouTube", "자바 강의");
    }

    private AiContentJudge judge(String key) {
        return new AiContentJudge(key, "test-model", "http://127.0.0.1:" + server.getAddress().getPort(), 5,
                JsonMapper.shared());
    }
}
