package com.growthon.gonggwasa.domain.device.service;

import com.growthon.gonggwasa.domain.device.dto.CreateLinkRequest;
import com.growthon.gonggwasa.domain.device.dto.CreateLinkResponse;
import com.growthon.gonggwasa.domain.device.dto.LinkInfoResponse;
import com.growthon.gonggwasa.domain.device.dto.PollLinkResponse;
import com.growthon.gonggwasa.domain.device.entity.DeviceLinkRequest;
import com.growthon.gonggwasa.domain.device.exception.code.DeviceErrorCode;
import com.growthon.gonggwasa.domain.device.repository.DeviceLinkRepository;
import com.growthon.gonggwasa.domain.user.entity.User;
import com.growthon.gonggwasa.domain.user.repository.UserRepository;
import com.growthon.gonggwasa.global.exception.CustomException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Helper "웹에서 연결하기"(코드 입력 없는 연결).
 * 1) Helper가 요청을 만든다(인증 없음): requestId(웹 주소에 쓰는 값), pollToken(Helper만 아는 비밀), 확인 코드를 받는다.
 * 2) 로그인한 사용자가 웹에서 기기 이름과 확인 코드를 Helper 화면과 비교해 승인한다.
 * 3) Helper가 pollToken으로 확인하다가 승인되면 기기 토큰을 한 번만 받는다.
 * 확인 코드는 남이 만든 요청 링크를 눌러 내 계정에 모르는 기기를 연결해 버리는 것을 막는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DeviceLinkService {
    private static final Duration TTL = Duration.ofMinutes(10);
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final String EXPIRED = "EXPIRED";

    private final DeviceLinkRepository links;
    private final DeviceService deviceService;
    private final UserRepository userRepository;
    private final AttemptLimiter limiter;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    @Transactional
    public CreateLinkResponse create(String clientKey, CreateLinkRequest request) {
        // 인증 없는 요청이라 주소별로 만들 수 있는 횟수를 제한한다(10분에 10번).
        String key = "link-create|" + clientKey;
        limiter.check(key);
        limiter.recordFailure(key);
        Instant now = clock.instant();
        links.deleteExpiredBefore(now.minus(Duration.ofDays(1)));
        String requestId = randomToken(18);
        String pollToken = randomToken(32);
        String confirmCode = randomCode(4);
        Instant expiresAt = now.plus(TTL);
        links.save(new DeviceLinkRequest(requestId, DeviceService.sha256(pollToken), confirmCode,
                request.deviceName().trim(), request.platform(), request.helperVersion(), now, expiresAt));
        return new CreateLinkResponse(requestId, pollToken, confirmCode, expiresAt);
    }

    /** 승인 화면에 보여 줄 요청 정보 */
    public LinkInfoResponse info(String requestId) {
        DeviceLinkRequest link = find(requestId);
        return new LinkInfoResponse(statusOf(link), link.getDeviceName(), link.getPlatform(),
                link.getConfirmCode(), link.getExpiresAt());
    }

    @Transactional
    public void approve(String requestId, Long userId) {
        find(requestId);
        if (links.approve(requestId, userId, clock.instant()) != 1) {
            throw new CustomException(DeviceErrorCode.LINK_INVALID);
        }
    }

    @Transactional
    public void deny(String requestId) {
        find(requestId);
        links.deny(requestId);
    }

    /** pollToken으로 승인 여부를 확인한다. 승인되면 기기를 등록하고 토큰을 한 번만 돌려준다. */
    @Transactional
    public PollLinkResponse poll(String requestId, String pollToken) {
        String key = "link-poll|" + requestId;
        limiter.check(key);
        DeviceLinkRequest link = links.findByRequestId(requestId).orElse(null);
        // 없는 요청과 틀린 토큰은 같은 응답(EXPIRED)으로 처리한다.
        if (link == null || !sameHash(link.getPollHash(), DeviceService.sha256(pollToken))) {
            limiter.recordFailure(key);
            return PollLinkResponse.of(EXPIRED);
        }
        String status = statusOf(link);
        if (!status.equals(DeviceLinkRequest.Status.APPROVED.name())) {
            return PollLinkResponse.of(status);
        }
        Instant now = clock.instant();
        if (links.consume(requestId, now) != 1) {
            return PollLinkResponse.of(EXPIRED);
        }
        var paired = deviceService.register(
                link.getUserId(), link.getDeviceName(), link.getPlatform(), link.getHelperVersion(), now);
        String nickname = userRepository.findById(link.getUserId()).map(User::getNickname).orElse(null);
        return new PollLinkResponse(status, paired.device().getId(), paired.token(), nickname);
    }

    private DeviceLinkRequest find(String requestId) {
        return links.findByRequestId(requestId)
                .orElseThrow(() -> new CustomException(DeviceErrorCode.LINK_NOT_FOUND));
    }

    private String statusOf(DeviceLinkRequest link) {
        if (link.getStatus() == DeviceLinkRequest.Status.CONSUMED) return EXPIRED;
        if (link.getStatus() == DeviceLinkRequest.Status.DENIED) return link.getStatus().name();
        if (!link.getExpiresAt().isAfter(clock.instant())) return EXPIRED;
        return link.getStatus().name();
    }

    private static boolean sameHash(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    private String randomToken(int size) {
        byte[] bytes = new byte[size];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String randomCode(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        return sb.toString();
    }
}
