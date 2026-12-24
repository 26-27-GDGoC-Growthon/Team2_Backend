package com.growthon.gonggwasa.domain.statistics.controller;

import com.growthon.gonggwasa.domain.statistics.dto.AnalysisResponse;
import com.growthon.gonggwasa.domain.statistics.dto.AppStatResponse;
import com.growthon.gonggwasa.domain.statistics.dto.DayStatResponse;
import com.growthon.gonggwasa.domain.statistics.dto.PeriodStatResponse;
import com.growthon.gonggwasa.domain.statistics.dto.RecommendationsResponse;
import com.growthon.gonggwasa.domain.statistics.dto.SummaryResponse;
import com.growthon.gonggwasa.domain.statistics.dto.TimeDistributionResponse;
import com.growthon.gonggwasa.domain.statistics.service.AnalysisService;
import com.growthon.gonggwasa.domain.statistics.service.StatisticsService;
import com.growthon.gonggwasa.domain.statistics.type.AnalysisPeriod;
import com.growthon.gonggwasa.global.exception.CustomException;
import com.growthon.gonggwasa.global.exception.code.CommonErrorCode;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** from/to는 사용자 시간대 기준 날짜(양 끝 포함)이며 생략하면 오늘까지 최근 7일, zone은 IANA 시간대(예: Asia/Seoul)다. */
@RestController
@RequestMapping("/api/statistics")
@RequiredArgsConstructor
public class StatisticsController {
    private final AnalysisService analysisService;
    private final StatisticsService statisticsService;
    private final Clock clock;

    @GetMapping("/summary")
    public SummaryResponse summary(
            @AuthenticationPrincipal Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "UTC") String zone
    ) {
        Window w = window(from, to, zone);
        return statisticsService.summary(userId, w.from(), w.to(), w.zone());
    }

    @GetMapping("/daily")
    public List<DayStatResponse> daily(
            @AuthenticationPrincipal Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "UTC") String zone
    ) {
        Window w = window(from, to, zone);
        return statisticsService.daily(userId, w.from(), w.to(), w.zone());
    }

    @GetMapping("/weekly")
    public List<PeriodStatResponse> weekly(
            @AuthenticationPrincipal Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "UTC") String zone
    ) {
        Window w = window(from, to, zone);
        return statisticsService.weekly(userId, w.from(), w.to(), w.zone());
    }

    @GetMapping("/monthly")
    public List<PeriodStatResponse> monthly(
            @AuthenticationPrincipal Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "UTC") String zone
    ) {
        Window w = window(from, to, zone);
        return statisticsService.monthly(userId, w.from(), w.to(), w.zone());
    }

    @GetMapping("/time-distribution")
    public TimeDistributionResponse timeDistribution(
            @AuthenticationPrincipal Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "UTC") String zone
    ) {
        Window w = window(from, to, zone);
        return statisticsService.timeDistribution(userId, w.from(), w.to(), w.zone());
    }

    @GetMapping("/applications")
    public List<AppStatResponse> applications(
            @AuthenticationPrincipal Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "UTC") String zone
    ) {
        Window w = window(from, to, zone);
        return statisticsService.applications(userId, w.from(), w.to(), w.zone());
    }

    @GetMapping("/recommendations")
    public RecommendationsResponse recommendations(
            @AuthenticationPrincipal Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "UTC") String zone
    ) {
        Window w = window(from, to, zone);
        return statisticsService.recommendations(userId, w.from(), w.to(), w.zone());
    }

    /** 공부 습관 분석 화면용 집계. period: TODAY | WEEK | MONTH */
    @GetMapping("/analysis")
    public AnalysisResponse analysis(
            @AuthenticationPrincipal Long userId,
            @RequestParam(defaultValue = "WEEK") AnalysisPeriod period,
            @RequestParam(defaultValue = "UTC") String zone
    ) {
        return analysisService.analyze(userId, period, zoneOf(zone));
    }

    private record Window(LocalDate from, LocalDate to, ZoneId zone) {}

    private Window window(LocalDate from, LocalDate to, String zone) {
        ZoneId zoneId = zoneOf(zone);
        LocalDate end = to != null ? to : clock.instant().atZone(zoneId).toLocalDate();
        LocalDate start = from != null ? from : end.minusDays(6);
        if (start.isAfter(end) || ChronoUnit.DAYS.between(start, end) >= StatisticsService.MAX_DAYS) {
            throw new CustomException(CommonErrorCode.INVALID_INPUT_VALUE);
        }
        return new Window(start, end, zoneId);
    }

    private static ZoneId zoneOf(String zone) {
        try {
            return ZoneId.of(zone);
        } catch (DateTimeException e) {
            throw new CustomException(CommonErrorCode.INVALID_INPUT_VALUE, e);
        }
    }
}
