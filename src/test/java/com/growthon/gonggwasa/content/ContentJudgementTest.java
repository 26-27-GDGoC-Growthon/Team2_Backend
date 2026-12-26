package com.growthon.gonggwasa.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.growthon.gonggwasa.ApiTestSupport;
import com.growthon.gonggwasa.domain.content.dto.ProgramJudgementResponse;
import com.growthon.gonggwasa.domain.content.type.ContentVerdict;
import com.growthon.gonggwasa.domain.content.type.ProgramVerdict;
import org.junit.jupiter.api.Test;

class ContentJudgementTest extends ApiTestSupport {

    @Test
    void 동의한_사용자의_프로그램을_판단하고_같은_이름은_다시_묻지_않는다() throws Exception {
        when(judge.judgeProgram(any(), eq("Steam-1"), anyBoolean()))
                .thenReturn(new ProgramJudgementResponse(ProgramVerdict.DISTRACTION, null));
        String token = consented();
        int session = startSession(token);

        assertEquals("DISTRACTION", program(token, session, "Steam-1").json("$.verdict"));
        assertEquals("DISTRACTION", program(token, session, " steam-1 ").json("$.verdict"));

        verify(judge, times(1)).judgeProgram(any(), any(), anyBoolean());
    }

    @Test
    void 판단하지_못한_결과는_저장하지_않고_다시_묻는다() throws Exception {
        when(judge.judgeProgram(any(), any(), anyBoolean())).thenReturn(ProgramJudgementResponse.UNKNOWN);
        String token = consented();
        int session = startSession(token);

        program(token, session, "모르는앱");
        assertEquals("UNKNOWN", program(token, session, "모르는앱").json("$.verdict"));

        verify(judge, times(2)).judgeProgram(any(), any(), anyBoolean());
    }

    @Test
    void 페이지_제목은_공부_목표와_함께_판단한다() throws Exception {
        when(judge.judgeTitle(eq("자바 공부"), eq("PROGRAMMING"), eq("YouTube"), eq("자바 강의")))
                .thenReturn(ContentVerdict.EDUCATIONAL);
        String token = consented();

        Result result = title(token, startSession(token), "자바 강의");

        assertEquals(200, result.status(), result.body());
        assertEquals("EDUCATIONAL", result.json("$.verdict"));
    }

    @Test
    void 동의하지_않았거나_남의_세션이거나_끝난_세션이면_거절한다() throws Exception {
        String noConsent = signup().token();
        int noConsentSession = startSession(noConsent);
        assertEquals(403, program(noConsent, noConsentSession, "a").status());
        assertEquals(403, title(noConsent, noConsentSession, "a").status());

        String token = consented();
        assertEquals(404, program(token, noConsentSession, "a").status());

        int session = startSession(token);
        assertEquals(200, post("/api/study-sessions/" + session + "/complete", token, null).status());
        assertEquals(409, program(token, session, "a").status());
    }

    @Test
    void 분당_호출_한도를_넘으면_막는다() throws Exception {
        when(judge.judgeTitle(any(), any(), any(), any())).thenReturn(ContentVerdict.UNKNOWN);
        String token = consented();
        int session = startSession(token);

        // 도중에 분이 바뀌어도 한 번은 한도를 넘도록 넉넉히 보낸다.
        int blocked = 0;
        for (int i = 0; i < 45; i++) {
            if (title(token, session, "제목" + i).status() == 429) {
                blocked++;
            }
        }

        assertEquals(true, blocked > 0);
    }

    @Test
    void PC_Helper는_쓸_수_있고_휴대폰은_쓸_수_없다() throws Exception {
        when(judge.judgeProgram(any(), any(), anyBoolean()))
                .thenReturn(new ProgramJudgementResponse(ProgramVerdict.STUDY, null));
        String token = consented();
        int session = startSession(token);

        assertEquals(200, program(pair(token, "DESKTOP").json("$.deviceToken"), session, "IDE").status());
        assertEquals(403, program(pair(token, "PHONE").json("$.deviceToken"), session, "IDE").status());
    }

    private String consented() throws Exception {
        String token = signup().token();
        Result result = patch("/api/settings/notifications", token, """
                {"programCheckConsent":true,"contentCheckConsent":true}""");
        assertEquals(200, result.status(), result.body());
        return token;
    }

    private Result program(String token, int session, String name) throws Exception {
        return post("/api/program-judgements", token, """
                {"sessionId":%d,"name":"%s"}""".formatted(session, name));
    }

    private Result title(String token, int session, String title) throws Exception {
        return post("/api/content-judgements", token, """
                {"sessionId":%d,"site":"YouTube","title":"%s"}""".formatted(session, title));
    }
}
