package com.growthon.gonggwasa.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.growthon.gonggwasa.ApiTestSupport;
import com.growthon.gonggwasa.domain.session.service.RetentionPurger;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 활동 기록이 딴짓 구간, 알림 이력, 통계로 이어지는 흐름 */
class StudyRecordTest extends ApiTestSupport {
    @Autowired
    private RetentionPurger purger;

    private String user;
    private String helper;
    private int sessionId;
    private String session;
    private Instant t;

    @BeforeEach
    void setUp() throws Exception {
        user = signup().token();
        helper = pair(user, "DESKTOP").json("$.deviceToken");
        sessionId = startSession(user);
        session = "/api/study-sessions/" + sessionId;
        t = Instant.now().plusSeconds(1).truncatedTo(ChronoUnit.SECONDS);
    }

    @Test
    void 같은_키의_딴짓은_한_구간으로_묶인다() throws Exception {
        recordActivities();

        Result episodes = get(session + "/distraction-episodes", helper);
        assertEquals(1, (int) episodes.json("$.length()"));
        assertEquals(45, (int) episodes.json("$[0].totalDistractionCandidateSeconds"));
        assertEquals(75, (int) episodes.json("$[0].rangeSeconds"));
        assertEquals(2, (int) episodes.json("$[0].distractionActivityCount"));

        // 끝난 구간은 다시 진행 중으로 돌아가지 않는다.
        String byKey = session + "/distraction-episodes/by-key/k1";
        assertEquals("COMPLETED", put(byKey, helper, """
                {"status":"COMPLETED"}""").json("$.status"));
        assertEquals("COMPLETED", put(byKey, helper, """
                {"status":"ACTIVE"}""").json("$.status"));
        assertEquals(404, get(session + "/distraction-episodes", signup().token()).status());
    }

    @Test
    void 알림을_다시_보내면_반응_시각만_채워진다() throws Exception {
        Result first = sendAlert("n1", "");
        assertEquals(201, first.status(), first.body());
        assertNull(first.json("$.respondedAt"));

        Result again = sendAlert("n1", ",\"respondedAt\":\"" + t.plusSeconds(3) + "\"");
        assertEquals(200, again.status(), again.body());
        assertNotNull(again.json("$.respondedAt"));

        Result list = get(session + "/notifications", user);
        assertEquals(1, (int) list.json("$.total"));
        assertEquals(1, (int) list.json("$.responded"));
    }

    @Test
    void 통계는_내_기록만_더한다() throws Exception {
        recordActivities();
        // 통계는 지금까지의 기록만 세므로 10분 전 기록으로 옮긴다.
        shift("study_sessions", "id", 10, ChronoUnit.MINUTES);
        shift("activity_logs", "session_id", 10, ChronoUnit.MINUTES);

        Result summary = get("/api/statistics/summary?zone=Asia/Seoul", user);
        assertEquals(1, (int) summary.json("$.distractionCount"));
        assertEquals(45, (int) summary.json("$.distractionCandidateSeconds"));
        assertEquals(30, (int) summary.json("$.estimatedStudySeconds"));
        assertEquals(5, (int) summary.json("$.unknownSeconds"));
        assertEquals("YouTube", get("/api/applications", user).json("$[0].appName"));

        assertEquals(0, (int) get("/api/statistics/summary", signup().token()).json("$.distractionCount"));
        assertEquals(403, get("/api/statistics/summary", helper).status());
    }

    @Test
    void 통계_화면에_필요한_API가_모두_응답한다() throws Exception {
        recordActivities();
        for (String path : new String[] {"daily", "weekly", "monthly", "applications", "time-distribution",
                "recommendations", "analysis"}) {
            Result result = get("/api/statistics/" + path + "?zone=Asia/Seoul", user);
            assertEquals(200, result.status(), path + " " + result.body());
        }
        for (String query : new String[] {"zone=Nope", "from=2026-01-02&to=2026-01-01", "from=abc"}) {
            assertEquals(400, get("/api/statistics/summary?" + query, user).status(), query);
        }
    }

    @Test
    void 보관_기간이_지난_끝난_세션만_지운다() throws Exception {
        recordActivities();
        sendAlert("n1", "");
        assertEquals(200, post(session + "/complete", user, null).status());
        shift("study_sessions", "id", 120, ChronoUnit.DAYS);
        int running = startSession(user);

        purger.purge();
        assertEquals(200, get(session, user).status());

        assertEquals(200, patch("/api/settings/notifications", user, """
                {"retentionMonths":3}""").status());
        purger.purge();
        assertEquals(404, get(session, user).status());
        assertEquals(200, get("/api/study-sessions/" + running, user).status());
        for (String table : new String[] {"activity_logs", "distraction_episodes", "notification_events"}) {
            assertEquals(0, count(table, "session_id", sessionId), table);
        }
    }

    /** 딴짓 30초 → 공부 30초 → 딴짓 15초 → 알 수 없음 5초 */
    private void recordActivities() throws Exception {
        String body = "{\"activities\":["
                + activity("a1", "YouTube", 0, 30, "DISTRACTION_CANDIDATE", "k1") + ","
                + activity("a2", "IDE", 30, 60, "STUDY_ESTIMATED", null) + ","
                + activity("a3", "YouTube", 60, 75, "DISTRACTION_CANDIDATE", "k1") + ","
                + activity("a4", "앱", 75, 80, "UNKNOWN", null) + "]}";
        Result result = post(session + "/activities/batch", helper, body);
        assertEquals(200, result.status(), result.body());
    }

    private String activity(String eventId, String app, int from, int to, String classification, String key) {
        return """
                {"eventId":"%s","appId":"app","appName":"%s","startedAt":"%s","endedAt":"%s","classification":"%s"%s}"""
                .formatted(sessionId + "-" + eventId, app, t.plusSeconds(from), t.plusSeconds(to), classification,
                        key == null ? "" : ",\"episodeKey\":\"" + key + "\"");
    }

    private Result sendAlert(String eventId, String extra) throws Exception {
        return post(session + "/notifications", helper, """
                {"eventId":"%s","notificationType":"FIRST","occurredAt":"%s"%s}""".formatted(sessionId + "-" + eventId, t, extra));
    }

    private void shift(String table, String idColumn, long amount, ChronoUnit unit) {
        db.query("select id, started_at, ended_at from " + table + " where " + idColumn + " = ?", rs -> {
            Timestamp ended = rs.getTimestamp("ended_at");
            db.update("update " + table + " set started_at = ?, ended_at = ? where id = ?",
                    Timestamp.from(rs.getTimestamp("started_at").toInstant().minus(amount, unit)),
                    ended == null ? null : Timestamp.from(ended.toInstant().minus(amount, unit)),
                    rs.getLong("id"));
        }, sessionId);
    }
}
