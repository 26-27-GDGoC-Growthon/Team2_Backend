package com.growthon.gonggwasa.domain.statistics.service;

import com.growthon.gonggwasa.domain.activity.entity.ActivityLog;
import com.growthon.gonggwasa.domain.activity.repository.ActivityLogRepository;
import com.growthon.gonggwasa.domain.activity.type.Classification;
import com.growthon.gonggwasa.domain.episode.service.EpisodeService;
import com.growthon.gonggwasa.domain.session.entity.StudyBreak;
import com.growthon.gonggwasa.domain.session.entity.StudySession;
import com.growthon.gonggwasa.domain.session.repository.StudyBreakRepository;
import com.growthon.gonggwasa.domain.session.repository.StudySessionRepository;
import com.growthon.gonggwasa.domain.session.type.SessionStatus;
import com.growthon.gonggwasa.domain.statistics.dto.AnalysisResponse;
import com.growthon.gonggwasa.domain.statistics.dto.AnalysisResponse.AppUsage;
import com.growthon.gonggwasa.domain.statistics.dto.AnalysisResponse.Bucket;
import com.growthon.gonggwasa.domain.statistics.dto.AnalysisResponse.Compared;
import com.growthon.gonggwasa.domain.statistics.dto.AnalysisResponse.Day;
import com.growthon.gonggwasa.domain.statistics.type.AnalysisPeriod;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공부 습관 분석 집계.
 *
 * <p>기간은 사용자 시간대 기준의 "최근 N일"(오늘=1, 이번 주=7, 이번 달=30)이고, 비교 대상은 바로 앞의 같은 길이 구간이다.
 * 공부 시간 = 세션 길이 - 휴식, 딴짓 = 사용자 수정이 반영된 분류가 DISTRACTION_CANDIDATE인 활동,
 * 평균 집중 유지 = 공부로 분류된 활동 길이의 평균.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalysisService {
    private static final int TIME_OF_DAY_DAYS = 28;
    private static final int[][] HOURS = {{0, 9}, {9, 12}, {12, 15}, {15, 18}, {18, 21}, {21, 24}};
    private static final String[] LABELS = {"새벽~오전 9시", "오전 9시~12시", "낮 12시~3시", "오후 3시~6시", "저녁 6시~9시", "밤 9시~12시"};

    private final StudySessionRepository sessions;
    private final StudyBreakRepository breaks;
    private final ActivityLogRepository activities;
    private final Clock clock;

    public AnalysisResponse analyze(Long userId, AnalysisPeriod period, ZoneId zone) {
        Instant now = clock.instant();
        LocalDate today = now.atZone(zone).toLocalDate();
        LocalDate fromDate = today.minusDays(period.getDays() - 1L);
        Instant from = fromDate.atStartOfDay(zone).toInstant();
        Instant prevFrom = fromDate.minusDays(period.getDays()).atStartOfDay(zone).toInstant();
        Instant tdFrom = today.minusDays(TIME_OF_DAY_DAYS - 1L).atStartOfDay(zone).toInstant();
        Instant earliest = prevFrom.isBefore(tdFrom) ? prevFrom : tdFrom;

        List<StudySession> all = sessions.findByUserIdAndStartedAtGreaterThanEqual(userId, earliest);
        Map<Long, Long> breakSeconds = breakSecondsBySession(all, now);
        List<ActivityLog> acts = activities.findByUserSince(userId, earliest);

        // ---- 세션 기반: 공부 시간, 마친 세션
        long study = 0;
        long prevStudy = 0;
        int completed = 0;
        long completedStudy = 0;
        Map<LocalDate, Long> studyByDay = new HashMap<>();
        for (StudySession s : all) {
            long sec = studySeconds(s, breakSeconds.getOrDefault(s.getId(), 0L), now);
            if (inRange(s.getStartedAt(), from, now)) {
                study += sec;
                studyByDay.merge(s.getStartedAt().atZone(zone).toLocalDate(), sec, Long::sum);
                if (s.getStatus() == SessionStatus.COMPLETED) {
                    completed++;
                    completedStudy += sec;
                }
            } else if (inRange(s.getStartedAt(), prevFrom, from)) {
                prevStudy += sec;
            }
        }

        // ---- 활동 기반: 딴짓, 평균 집중, 앱, 시간대
        long focusSum = 0;
        int focusN = 0;
        long prevFocusSum = 0;
        int prevFocusN = 0;
        // 현재 기간과 이전 기간의 딴짓 후보 활동을 각각 수집한다.
        int distActivities = 0; // 기록(15초 조각) 수: 앱별 사용 횟수의 분모
        List<ActivityLog> curDist = new ArrayList<>();
        List<ActivityLog> prevDist = new ArrayList<>();
        List<ActivityLog> sortedActs = acts.stream().sorted(Comparator.comparing(ActivityLog::getStartedAt)).toList();
        Map<LocalDate, Integer> distByDay = new HashMap<>();
        Map<String, int[]> appCounts = new HashMap<>(); // [count, seconds]
        int[] hourBuckets = new int[HOURS.length];
        int tdTotal = 0;
        for (ActivityLog a : sortedActs) {
            Classification c = a.getEffectiveClassification();
            Instant at = a.getStartedAt();
            boolean current = inRange(at, from, now);
            boolean previous = inRange(at, prevFrom, from);
            if (c == Classification.DISTRACTION_CANDIDATE) {
                // 딴짓 횟수는 세션 시작일을 기준으로 집계한다.
                Instant sessionStart = a.getSession().getStartedAt();

                if (inRange(sessionStart, from, now)) {
                    curDist.add(a);
                } else if (inRange(sessionStart, prevFrom, from)) {
                    prevDist.add(a);
                }

                // 앱별 사용 통계는 기존 활동 시각 기준을 유지한다.
                if (current) {
                    distActivities++;
                    int[] v = appCounts.computeIfAbsent(a.getAppName(), k -> new int[2]);
                    v[0]++;
                    v[1] += (int) a.durationSeconds();
                }
                if (inRange(at, tdFrom, now)) {
                    int hour = at.atZone(zone).getHour();
                    for (int i = 0; i < HOURS.length; i++) {
                        if (hour >= HOURS[i][0] && hour < HOURS[i][1]) {
                            hourBuckets[i]++;
                            tdTotal++;
                            break;
                        }
                    }
                }
            } else if (c == Classification.STUDY_ESTIMATED) {
                if (current) { focusSum += a.durationSeconds(); focusN++; }
                else if (previous) { prevFocusSum += a.durationSeconds(); prevFocusN++; }
            }
        }

        List<Day> days = new ArrayList<>();
        // 요약 통계와 동일한 기준으로 딴짓 횟수를 계산한다.
        List<List<ActivityLog>> currentOccurrences =
                StatisticsService.occurrences(curDist);

        int currentCount = currentOccurrences.size();
        int previousCount = StatisticsService.occurrences(prevDist).size();

        // 일별 딴짓 횟수는 세션 시작일 기준으로 집계한다.
        for (List<ActivityLog> group : currentOccurrences) {
            LocalDate date = group.get(0)
                    .getSession()
                    .getStartedAt()
                    .atZone(zone)
                    .toLocalDate();

            distByDay.merge(date, 1, Integer::sum);
        }
        for (int i = 0; i < period.getDays(); i++) {
            LocalDate d = fromDate.plusDays(i);
            days.add(new Day(d, studyByDay.getOrDefault(d, 0L), distByDay.getOrDefault(d, 0)));
        }
        List<Bucket> buckets = new ArrayList<>();
        for (int i = 0; i < HOURS.length; i++) {
            buckets.add(new Bucket(LABELS[i], HOURS[i][0], HOURS[i][1], hourBuckets[i]));
        }
        List<AppUsage> apps = appCounts.entrySet().stream()
                .map(e -> new AppUsage(e.getKey(), e.getValue()[0], e.getValue()[1]))
                .sorted(Comparator.comparingInt(AppUsage::count).reversed().thenComparing(AppUsage::appName))
                .limit(3).toList();

        return new AnalysisResponse(period, zone.getId(), fromDate, today, days,
                new Compared(study, prevStudy), new Compared(currentCount, previousCount),
                new Compared(focusN == 0 ? 0 : focusSum / focusN, prevFocusN == 0 ? 0 : prevFocusSum / prevFocusN),
                completed, completed == 0 ? 0 : completedStudy / completed,
                buckets, tdTotal, TIME_OF_DAY_DAYS / 7, apps, distActivities,
                EpisodeService.countRuns(curDist));
    }

    private static boolean inRange(Instant t, Instant from, Instant toExclusive) {
        return !t.isBefore(from) && t.isBefore(toExclusive);
    }

    private Map<Long, Long> breakSecondsBySession(List<StudySession> list, Instant now) {
        Map<Long, Long> out = new HashMap<>();
        if (list.isEmpty()) return out;
        for (StudyBreak b : breaks.findBySessionIdIn(list.stream().map(StudySession::getId).toList())) {
            Instant end = b.getEndedAt() != null ? b.getEndedAt() : now;
            out.merge(b.getSession().getId(), Duration.between(b.getStartedAt(), end).toSeconds(), Long::sum);
        }
        return out;
    }

    private static long studySeconds(StudySession s, long breakSec, Instant now) {
        Instant end = s.getEndedAt() != null ? s.getEndedAt() : now;
        return Math.max(0, Duration.between(s.getStartedAt(), end).toSeconds() - breakSec);
    }
}
