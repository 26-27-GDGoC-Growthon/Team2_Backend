package com.growthon.gonggwasa.domain.statistics.service;

import com.growthon.gonggwasa.domain.activity.entity.ActivityLog;
import com.growthon.gonggwasa.domain.activity.repository.ActivityLogRepository;
import com.growthon.gonggwasa.domain.activity.type.Classification;
import com.growthon.gonggwasa.domain.episode.service.EpisodeService;
import com.growthon.gonggwasa.domain.session.entity.StudyBreak;
import com.growthon.gonggwasa.domain.session.entity.StudySession;
import com.growthon.gonggwasa.domain.session.repository.StudyBreakRepository;
import com.growthon.gonggwasa.domain.session.repository.StudySessionRepository;
import com.growthon.gonggwasa.domain.statistics.dto.AppStatResponse;
import com.growthon.gonggwasa.domain.statistics.dto.DayStatResponse;
import com.growthon.gonggwasa.domain.statistics.dto.PeriodStatResponse;
import com.growthon.gonggwasa.domain.statistics.dto.RecommendationsResponse;
import com.growthon.gonggwasa.domain.statistics.dto.RecommendationsResponse.Recommendation;
import com.growthon.gonggwasa.domain.statistics.dto.StatisticsRange;
import com.growthon.gonggwasa.domain.statistics.dto.SummaryResponse;
import com.growthon.gonggwasa.domain.statistics.dto.SummaryResponse.FirstDistraction;
import com.growthon.gonggwasa.domain.statistics.dto.TimeDistributionResponse;
import com.growthon.gonggwasa.domain.statistics.dto.TimeDistributionResponse.HourStat;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.UnaryOperator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공부 통계. 기간은 [from, to](사용자 시간대 기준 날짜, 양 끝 포함).
 *
 * <p>공부 시간 = 세션 길이 - 휴식(세션 시작일 기준). 딴짓 발생 횟수 = 딴짓 구간 수이고, 구간이 없는 기록은
 * 같은 프로그램의 이어지는 기록(간격 5초 이하)을 하나로 묶어 센다. "확인된" 시간 = 사용자가 직접 분류한 기록.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatisticsService {
    public static final int MAX_DAYS = 366;
    /** 시간대별 딴짓 비율은 공부 시간이 이 정도(초) 이상일 때만 계산한다(적은 표본으로 단정하지 않기 위해). */
    private static final int MIN_STUDY_SECONDS_FOR_RATE = 600;

    private final StudySessionRepository sessions;
    private final StudyBreakRepository breaks;
    private final ActivityLogRepository activities;
    private final Clock clock;

    /** 조회 범위의 원자료. */
    private record Data(StatisticsRange range, ZoneId zone, Instant now, List<StudySession> sessions, Map<Long, Long> breakSeconds,
                        List<ActivityLog> activities) {}

    private Data load(Long userId, LocalDate from, LocalDate to, ZoneId zone) {
        Instant now = clock.instant();
        Instant start = from.atStartOfDay(zone).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(zone).toInstant();
        List<StudySession> list = sessions.findByUserIdAndStartedAtGreaterThanEqual(userId, start).stream()
                .filter(s -> s.getStartedAt().isBefore(end)).toList();
        Map<Long, Long> breakSec = new HashMap<>();
        if (!list.isEmpty()) {
            for (StudyBreak b : breaks.findBySessionIdIn(list.stream().map(StudySession::getId).toList())) {
                Instant e = b.getEndedAt() != null ? b.getEndedAt() : now;
                breakSec.merge(b.getSession().getId(), Duration.between(b.getStartedAt(), e).toSeconds(), Long::sum);
            }
        }
        Set<Long> ids = new HashSet<>(list.stream().map(StudySession::getId).toList());
        List<ActivityLog> acts = activities.findByUserSince(userId, start).stream()
                .filter(a -> ids.contains(a.getSession().getId())).sorted(Comparator.comparing(ActivityLog::getStartedAt)).toList();
        return new Data(new StatisticsRange(from, to, zone.getId()), zone, now, list, breakSec, acts);
    }

    /**
     * 딴짓 "발생" 목록. 딴짓 흐름에 속한 후보 활동은 흐름 하나가 한 번의 발생이고(프로그램을 여러 번 바꿔도
     * 횟수가 늘지 않는다), 흐름이 없는 예전·수동 기록은 같은 세션·같은 프로그램의 이어지는 기록(간격 5초 이하)을 하나로 묶는다.
     * 사용자가 공부로 고쳐 후보가 남지 않은 흐름은 나타나지 않는다. 각 발생은 활동 목록이다.
     */
    static List<List<ActivityLog>> occurrences(List<ActivityLog> sortedByStart) {
        List<List<ActivityLog>> out = new ArrayList<>();
        Map<String, List<ActivityLog>> open = new HashMap<>();
        Map<Long, List<ActivityLog>> byEpisode = new HashMap<>();
        for (ActivityLog a : sortedByStart) {
            if (a.getEffectiveClassification() != Classification.DISTRACTION_CANDIDATE) continue;
            if (a.getEpisodeId() != null) {
                List<ActivityLog> ep = byEpisode.get(a.getEpisodeId());
                if (ep == null) {
                    ep = new ArrayList<>();
                    byEpisode.put(a.getEpisodeId(), ep);
                    out.add(ep);
                }
                ep.add(a);
                continue;
            }
            String key = a.getSession().getId() + "|" + a.getAppName();
            List<ActivityLog> cur = open.get(key);
            if (cur != null) {
                ActivityLog last = cur.get(cur.size() - 1);
                if (a.isContinuousWith(last)) {
                    cur.add(a);
                    continue;
                }
            }
            List<ActivityLog> fresh = new ArrayList<>();
            fresh.add(a);
            open.put(key, fresh);
            out.add(fresh);
        }
        return out;
    }

    private static long studySeconds(StudySession s, long breakSec, Instant now) {
        Instant end = s.getEndedAt() != null ? s.getEndedAt() : now;
        return Math.max(0, Duration.between(s.getStartedAt(), end).toSeconds() - breakSec);
    }

    // ---- summary ----

    public SummaryResponse summary(Long userId, LocalDate from, LocalDate to, ZoneId zone) {
        Data d = load(userId, from, to, zone);
        long total = 0, brk = 0, estStudy = 0, confStudy = 0, estDist = 0, confDist = 0, unknown = 0;
        for (StudySession s : d.sessions) {
            Instant end = s.getEndedAt() != null ? s.getEndedAt() : d.now;
            total += Math.max(0, Duration.between(s.getStartedAt(), end).toSeconds());
            brk += d.breakSeconds.getOrDefault(s.getId(), 0L);
        }
        for (ActivityLog a : d.activities) {
            boolean confirmed = a.getUserClassification() != null;
            long sec = a.durationSeconds();
            switch (a.getEffectiveClassification()) {
                case STUDY_ESTIMATED -> { if (confirmed) confStudy += sec; else estStudy += sec; }
                case DISTRACTION_CANDIDATE -> { if (confirmed) confDist += sec; else estDist += sec; }
                case UNKNOWN -> unknown += sec;
                default -> { }
            }
        }
        List<List<ActivityLog>> occ = occurrences(d.activities);
        return new SummaryResponse(d.range, d.sessions.size(), total, estStudy, confStudy, estDist, confDist, unknown, brk,
                occ.size(), firstDistraction(d, occ),
                EpisodeService.countRuns(d.activities));
    }

    /** 세션 시작부터 첫 딴짓까지의 시간. 딴짓이 없던 세션은 0초가 아니라 평균에서 제외하고 개수를 따로 알린다. */
    private FirstDistraction firstDistraction(Data d, List<List<ActivityLog>> occ) {
        Map<Long, Instant> firstBySession = new HashMap<>();
        for (List<ActivityLog> o : occ) {
            Instant at = o.get(0).getStartedAt();
            firstBySession.merge(o.get(0).getSession().getId(), at, (x, y) -> x.isBefore(y) ? x : y);
        }
        long sum = 0;
        int n = 0;
        for (StudySession s : d.sessions) {
            Instant at = firstBySession.get(s.getId());
            if (at == null) continue;
            sum += Math.max(0, Duration.between(s.getStartedAt(), at).toSeconds());
            n++;
        }
        return new FirstDistraction(n == 0 ? null : sum / n, n, d.sessions.size() - n);
    }

    // ---- daily / weekly / monthly ----

    private List<DayStatResponse> days(Data d) {
        Map<LocalDate, long[]> m = new TreeMap<>(); // [sessions, studySeconds, distractions]
        for (LocalDate x = d.range.from(); !x.isAfter(d.range.to()); x = x.plusDays(1)) m.put(x, new long[3]);
        for (StudySession s : d.sessions) {
            long[] v = m.get(s.getStartedAt().atZone(d.zone).toLocalDate());
            if (v == null) continue;
            v[0]++;
            v[1] += studySeconds(s, d.breakSeconds.getOrDefault(s.getId(), 0L), d.now);
        }
        // 딴짓 횟수도 공부 시간과 동일하게 세션 시작일을 기준으로 집계한다.
        for (List<ActivityLog> o : occurrences(d.activities)) {
            LocalDate date = o.get(0)
                    .getSession()
                    .getStartedAt()
                    .atZone(d.zone)
                    .toLocalDate();

            long[] v = m.get(date);
            if (v != null) v[2]++;
        }
        List<DayStatResponse> out = new ArrayList<>();
        m.forEach((k, v) -> out.add(new DayStatResponse(k, (int) v[0], v[1], (int) v[2])));
        return out;
    }

    public List<DayStatResponse> daily(Long userId, LocalDate from, LocalDate to, ZoneId zone) {
        return days(load(userId, from, to, zone));
    }

    /** 주(월요일 시작) 단위. 범위 양 끝의 주는 범위 안의 날짜만 합친다. */
    public List<PeriodStatResponse> weekly(Long userId, LocalDate from, LocalDate to, ZoneId zone) {
        return group(days(load(userId, from, to, zone)), x -> x.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), from, to,
                start -> start.plusDays(6));
    }

    public List<PeriodStatResponse> monthly(Long userId, LocalDate from, LocalDate to, ZoneId zone) {
        return group(days(load(userId, from, to, zone)), x -> x.withDayOfMonth(1), from, to,
                start -> YearMonth.from(start).atEndOfMonth());
    }

    private static List<PeriodStatResponse> group(List<DayStatResponse> days, UnaryOperator<LocalDate> keyOf, LocalDate from,
                                          LocalDate to, UnaryOperator<LocalDate> endOf) {
        Map<LocalDate, long[]> m = new TreeMap<>();
        for (DayStatResponse x : days) {
            long[] v = m.computeIfAbsent(keyOf.apply(x.date()), k -> new long[3]);
            v[0] += x.sessionCount();
            v[1] += x.studySeconds();
            v[2] += x.distractionCount();
        }
        List<PeriodStatResponse> out = new ArrayList<>();
        m.forEach((k, v) -> {
            LocalDate start = k.isBefore(from) ? from : k;
            LocalDate e = endOf.apply(k);
            out.add(new PeriodStatResponse(start, e.isAfter(to) ? to : e, (int) v[0], v[1], (int) v[2]));
        });
        return out;
    }

    // ---- 시간대별 분포 ----

    /** 시간(0~23)별 공부 시간과 딴짓 발생 횟수, 그리고 공부 1시간당 딴짓 횟수. 공부 시간이 너무 적으면 비율은 null. */
    public TimeDistributionResponse timeDistribution(Long userId, LocalDate from, LocalDate to, ZoneId zone) {
        Data d = load(userId, from, to, zone);
        long[] study = new long[24];
        int[] dist = new int[24];
        for (ActivityLog a : d.activities) {
            if (a.getEffectiveClassification() != Classification.STUDY_ESTIMATED) continue;
            // 시간 경계를 넘는 기록은 걸친 시간대에 나눠 담는다.
            Instant t = a.getStartedAt();
            while (t.isBefore(a.getEndedAt())) {
                var zt = t.atZone(zone);
                Instant next = zt.truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant();
                Instant segEnd = next.isBefore(a.getEndedAt()) ? next : a.getEndedAt();
                study[zt.getHour()] += Duration.between(t, segEnd).toSeconds();
                t = segEnd;
            }
        }
        for (List<ActivityLog> o : occurrences(d.activities)) dist[o.get(0).getStartedAt().atZone(zone).getHour()]++;
        List<HourStat> hours = new ArrayList<>();
        for (int h = 0; h < 24; h++) {
            Double rate = study[h] >= MIN_STUDY_SECONDS_FOR_RATE ? Math.round(dist[h] / (study[h] / 3600.0) * 10) / 10.0 : null;
            hours.add(new HourStat(h, study[h], dist[h], rate));
        }
        return new TimeDistributionResponse(d.range, hours, MIN_STUDY_SECONDS_FOR_RATE);
    }

    // ---- 프로그램별 ----

    public List<AppStatResponse> applications(Long userId, LocalDate from, LocalDate to, ZoneId zone) {
        Data d = load(userId, from, to, zone);
        Map<String, long[]> m = new HashMap<>(); // [count, total, study, distraction, unknown]
        for (ActivityLog a : d.activities) {
            if (a.getEffectiveClassification() == Classification.BREAK) continue;
            long[] v = m.computeIfAbsent(a.getAppName(), k -> new long[5]);
            long sec = a.durationSeconds();
            v[0]++;
            v[1] += sec;
            switch (a.getEffectiveClassification()) {
                case STUDY_ESTIMATED -> v[2] += sec;
                case DISTRACTION_CANDIDATE -> v[3] += sec;
                case UNKNOWN -> v[4] += sec;
                default -> { }
            }
        }
        List<AppStatResponse> out = new ArrayList<>();
        m.forEach((k, v) -> out.add(new AppStatResponse(k, (int) v[0], v[1], v[2], v[3], v[4])));
        out.sort(Comparator.comparingLong(AppStatResponse::seconds).reversed().thenComparing(AppStatResponse::appName));
        return out;
    }

    // ---- 추천(규칙 기반) ----

    private static final int MIN_SESSIONS = 3;
    private static final long MIN_TOTAL_STUDY_SECONDS = 3600;

    /** 확정적인 진단이 아니라 기록에서 보이는 경향을 알려 주는 규칙 기반 제안. 기록이 부족하면 부족하다고 알린다. */
    public RecommendationsResponse recommendations(Long userId, LocalDate from, LocalDate to, ZoneId zone) {
        Data d = load(userId, from, to, zone);
        long studyTotal = 0;
        for (StudySession s : d.sessions) studyTotal += studySeconds(s, d.breakSeconds.getOrDefault(s.getId(), 0L), d.now);
        if (d.sessions.size() < MIN_SESSIONS || studyTotal < MIN_TOTAL_STUDY_SECONDS) {
            return new RecommendationsResponse(d.range, false, "기록이 아직 충분하지 않아요. 공부 시도가 " + MIN_SESSIONS
                    + "번 이상, 공부 시간이 1시간 이상 쌓이면 경향을 알려 드릴게요.", List.of());
        }
        List<List<ActivityLog>> occ = occurrences(d.activities);
        List<Recommendation> items = new ArrayList<>();

        // 1) 특정 시간대에 딴짓이 반복
        if (occ.size() >= 5) {
            int[] byHour = new int[24];
            for (List<ActivityLog> o : occ) byHour[o.get(0).getStartedAt().atZone(d.zone).getHour()]++;
            int bestStart = -1, best = 0;
            for (int h = 0; h < 24; h++) {
                int c = byHour[h] + byHour[(h + 1) % 24];
                if (c > best) { best = c; bestStart = h; }
            }
            if (best * 100 >= occ.size() * 40) {
                items.add(new Recommendation("TIME_OF_DAY", "특정 시간대에 딴짓이 몰려 있어요",
                        String.format("%d시~%d시 사이에 딴짓이 자주 생기는 편이에요. 이 시간대에는 25분 정도씩 짧게 나누어 공부해 보는 것도 방법이에요.",
                                bestStart, (bestStart + 2) % 24 == 0 ? 24 : (bestStart + 2) % 24),
                        "딴짓 " + occ.size() + "번 중 " + best + "번이 이 시간대"));
            }
        }
        // 2) 첫 딴짓까지 평균 시간이 짧음
        FirstDistraction fd = firstDistraction(d, occ);
        if (fd.averageSeconds() != null && fd.sessionsWithDistraction() >= 3 && fd.averageSeconds() < 600) {
            items.add(new Recommendation("EARLY_DISTRACTION", "공부를 시작하고 얼마 안 돼 딴짓이 생기는 편이에요",
                    "공부 시작 후 평균 " + (fd.averageSeconds() / 60) + "분 만에 첫 딴짓이 나타났어요. 공부와 휴식 간격을 조정하거나 시작 전에 준비를 마쳐 보는 것도 방법이에요.",
                    "딴짓이 있었던 " + fd.sessionsWithDistraction() + "번의 공부 시도 기준(딴짓이 없던 " + fd.sessionsWithoutDistraction() + "번의 공부 시도 제외)"));
        }
        String notice = items.isEmpty() ? "지금까지의 기록에서는 눈에 띄는 경향이 없어요. 기록이 더 쌓이면 다시 살펴볼게요." : "기록에서 보이는 경향일 뿐, 정답은 아니에요.";
        return new RecommendationsResponse(d.range, true, notice, items);
    }
}
