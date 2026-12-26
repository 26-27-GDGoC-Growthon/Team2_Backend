package com.growthon.gonggwasa.device;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.jayway.jsonpath.JsonPath;
import com.growthon.gonggwasa.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MvcResult;

class DeviceApiTest extends ApiTestSupport {

    @Test
    void 연결_코드로_PC를_등록하고_상태를_보낸다() throws Exception {
        Account account = signup();
        String code = post("/api/device-pairings", account.token(), null).json("$.code");

        Result device = confirmPairing(code, "MACOS");
        assertEquals(201, device.status(), device.body());
        assertEquals(account.nickname(), device.json("$.nickname"));
        // 코드는 한 번만 쓸 수 있다.
        assertEquals(400, confirmPairing(code, "MACOS").status());

        int id = device.json("$.deviceId");
        String helper = device.json("$.deviceToken");
        assertEquals("DISCONNECTED", get("/api/devices/" + id, account.token()).json("$.status"));
        assertEquals(200, post("/api/devices/" + id + "/heartbeat", helper, null).status());
        assertEquals("CONNECTED", get("/api/devices/" + id, account.token()).json("$.status"));
    }

    @Test
    void 기기_토큰은_정해진_API만_쓸_수_있다() throws Exception {
        String user = signup().token();
        Result pc = pair(user, "DESKTOP");
        String helper = pc.json("$.deviceToken");
        String phone = pair(user, "PHONE").json("$.deviceToken");

        assertEquals(200, get("/api/web-focus", helper).status());
        assertEquals(403, get("/api/study-prep", helper).status());
        assertEquals(403, get("/api/users/me", helper).status());
        assertEquals(200, get("/api/study-prep", phone).status());
        assertEquals(403, get("/api/web-focus", phone).status());
        assertEquals(404, get("/api/devices/" + pc.json("$.deviceId"), signup().token()).status());
    }

    @Test
    void 탈퇴하면_기기와_설정도_지워진다() throws Exception {
        String user = signup().token();
        String helper = pair(user, "DESKTOP").json("$.deviceToken");
        assertEquals(200, patch("/api/settings/notifications", user, """
                {"enabled":false}""").status());
        int userId = get("/api/users/me", user).json("$.id");

        assertEquals(204, delete("/api/users/me", user).status());

        assertEquals(0, count("devices", "user_id", userId));
        assertEquals(0, count("notification_settings", "user_id", userId));
        assertEquals(401, get("/api/web-focus", helper).status());
    }

    @Test
    void 연결_요청을_승인하면_기기_토큰을_한_번_받는다() throws Exception {
        String user = signup().token();
        Result link = post("/api/device-links", null, """
                {"deviceName":"Mac","platform":"MACOS"}""");
        String url = "/api/device-links/" + link.json("$.requestId");
        String poll = """
                {"pollToken":"%s"}""".formatted((String) link.json("$.pollToken"));

        assertEquals("PENDING", post(url + "/poll", null, poll).json("$.status"));
        assertEquals(204, post(url + "/approve", user, null).status());
        Result approved = post(url + "/poll", null, poll);
        assertEquals("APPROVED", approved.json("$.status"));
        assertNotNull(approved.json("$.deviceToken"));
        assertEquals("EXPIRED", post(url + "/poll", null, poll).json("$.status"));
    }

    @Test
    void 연결_코드를_계속_틀리면_막는다() throws Exception {
        int last = 0;
        for (int i = 0; i < 11; i++) {
            last = confirmPairing("AAAA-AAAA", "MACOS").status();
        }

        assertEquals(429, last);
    }

    @Test
    void 설정이_바뀌면_기다리던_요청에_알려준다() throws Exception {
        String user = signup().token();
        String first = finish(events("", user));
        int version = JsonPath.read(first, "$.version");

        MvcResult waiting = events("?since=" + version, user);
        patch("/api/settings/notifications", user, """
                {"enabled":false}""");

        assertEquals("NOTIFICATION_SETTINGS_UPDATED", JsonPath.read(finish(waiting), "$.events[0].type"));
    }

    private MvcResult events(String query, String token) throws Exception {
        return mvc.perform(request(HttpMethod.GET, "/api/realtime/events" + query)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)).andReturn();
    }

    private String finish(MvcResult result) throws Exception {
        return mvc.perform(asyncDispatch(result)).andReturn().getResponse().getContentAsString();
    }
}
