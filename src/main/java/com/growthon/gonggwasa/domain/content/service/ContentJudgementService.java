package com.growthon.gonggwasa.domain.content.service;

import com.growthon.gonggwasa.domain.content.dto.ContentJudgementRequest;
import com.growthon.gonggwasa.domain.content.dto.ProgramJudgementRequest;
import com.growthon.gonggwasa.domain.content.dto.ProgramJudgementResponse;
import com.growthon.gonggwasa.domain.content.exception.code.ContentErrorCode;
import com.growthon.gonggwasa.domain.content.type.ContentVerdict;
import com.growthon.gonggwasa.domain.content.type.ProgramVerdict;
import com.growthon.gonggwasa.domain.session.entity.StudySession;
import com.growthon.gonggwasa.domain.session.exception.code.SessionErrorCode;
import com.growthon.gonggwasa.domain.session.repository.StudySessionRepository;
import com.growthon.gonggwasa.domain.settings.entity.NotificationSettings;
import com.growthon.gonggwasa.domain.settings.repository.NotificationSettingsRepository;
import com.growthon.gonggwasa.global.exception.CustomException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 프로그램 이름과 페이지 제목 판단. 동의한 사용자의 진행 중인 세션에서만 쓸 수 있다.
 * 이름과 제목은 DB와 로그에 남기지 않고, 같은 것을 다시 묻지 않도록 메모리에만 잠시 둔다.
 */
@Service
@RequiredArgsConstructor
public class ContentJudgementService {
    private static final int MAX_NAME = 100;
    private static final int MAX_TITLE = 150;
    private static final int MAX_CACHE = 5000;
    private static final Duration CACHE_TTL = Duration.ofHours(12);
    /** 사용자별 분당 AI 호출 한도. 캐시로 답한 요청은 세지 않는다. */
    private static final int MAX_PROGRAM_CALLS = 60;
    private static final int MAX_TITLE_CALLS = 20;

    private record Cached<T>(T value, Instant at) {}
    private record Window(long minute, int count) {}

    private final NotificationSettingsRepository settingsRepository;
    private final StudySessionRepository sessionRepository;
    private final ContentJudge judge;
    private final Clock clock;
    private final Map<List<Object>, Cached<ProgramJudgementResponse>> programCache = new ConcurrentHashMap<>();
    private final Map<List<Object>, Cached<ContentVerdict>> titleCache = new ConcurrentHashMap<>();
    private final Map<Long, Window> programCalls = new ConcurrentHashMap<>();
    private final Map<Long, Window> titleCalls = new ConcurrentHashMap<>();

    /** 1단계: 이름만 보고 판단한다. 이름과 공부 유형만 쓰므로 사용자끼리 캐시를 함께 쓴다. */
    public ProgramJudgementResponse judgeProgram(Long userId, ProgramJudgementRequest request) {
        StudySession session = requireSession(
                userId, request.sessionId(), NotificationSettings::isProgramCheckConsent);
        String name = normalize(request.name(), MAX_NAME);
        if (name.isEmpty()) {
            return ProgramJudgementResponse.UNKNOWN;
        }
        boolean site = Boolean.TRUE.equals(request.site());
        List<Object> key = List.of(session.getStudyType(), site, name.toLowerCase(Locale.ROOT));
        ProgramJudgementResponse cached = lookup(programCache, key);
        if (cached != null) {
            return cached;
        }
        countCall(programCalls, userId, MAX_PROGRAM_CALLS);
        ProgramJudgementResponse result = judge.judgeProgram(session.getStudyType().name(), name, site);
        // 판단하지 못한 결과는 다음에 다시 시도하도록 저장하지 않는다.
        if (result.verdict() != ProgramVerdict.UNKNOWN) {
            store(programCache, key, result);
        }
        return result;
    }

    /** 2단계: 이름만으로 애매한 사이트의 페이지 제목을 공부 목표와 함께 판단한다. */
    public ContentVerdict judgeTitle(Long userId, ContentJudgementRequest request) {
        StudySession session = requireSession(
                userId, request.sessionId(), NotificationSettings::isContentCheckConsent);
        String title = normalize(request.title(), MAX_TITLE);
        if (title.isEmpty()) {
            return ContentVerdict.UNKNOWN;
        }
        List<Object> key = List.of(session.getId(), session.getGoal(), session.getStudyType(), request.site(), title);
        ContentVerdict cached = lookup(titleCache, key);
        if (cached != null) {
            return cached;
        }
        countCall(titleCalls, userId, MAX_TITLE_CALLS);
        ContentVerdict result = judge.judgeTitle(
                session.getGoal(), session.getStudyType().name(), request.site(), title);
        if (result != ContentVerdict.UNKNOWN) {
            store(titleCache, key, result);
        }
        return result;
    }

    private StudySession requireSession(Long userId, Long sessionId, Predicate<NotificationSettings> consent) {
        if (settingsRepository.findByUserId(userId).filter(consent).isEmpty()) {
            throw new CustomException(ContentErrorCode.NOT_CONSENTED);
        }
        StudySession session = sessionRepository.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new CustomException(SessionErrorCode.SESSION_NOT_FOUND));
        if (!session.isActive()) {
            throw new CustomException(SessionErrorCode.INVALID_SESSION_STATE);
        }
        return session;
    }

    private <T> T lookup(Map<List<Object>, Cached<T>> cache, List<Object> key) {
        Cached<T> hit = cache.get(key);
        return hit != null && hit.at().plus(CACHE_TTL).isAfter(clock.instant()) ? hit.value() : null;
    }

    private <T> void store(Map<List<Object>, Cached<T>> cache, List<Object> key, T value) {
        if (cache.size() >= MAX_CACHE) {
            cache.clear();
        }
        cache.put(key, new Cached<>(value, clock.instant()));
    }

    private void countCall(Map<Long, Window> calls, Long userId, int max) {
        long minute = clock.instant().getEpochSecond() / 60;
        Window window = calls.merge(userId, new Window(minute, 1),
                (old, first) -> old.minute() == minute ? new Window(minute, old.count() + 1) : first);
        if (window.count() > max) {
            throw new CustomException(ContentErrorCode.TOO_MANY_JUDGEMENTS);
        }
    }

    /** 제어 문자를 없애고 공백과 길이를 줄인다. */
    static String normalize(String raw, int max) {
        String s = raw.replaceAll("[\\p{Cntrl}\\s]+", " ").strip();
        return s.length() > max ? s.substring(0, max) : s;
    }
}
