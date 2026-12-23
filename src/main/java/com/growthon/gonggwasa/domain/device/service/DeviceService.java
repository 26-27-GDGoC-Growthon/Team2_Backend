package com.growthon.gonggwasa.domain.device.service;

import com.growthon.gonggwasa.domain.device.entity.Device;
import com.growthon.gonggwasa.domain.device.entity.DevicePairing;
import com.growthon.gonggwasa.domain.device.exception.code.DeviceErrorCode;
import com.growthon.gonggwasa.domain.device.repository.DevicePairingRepository;
import com.growthon.gonggwasa.domain.device.repository.DeviceRepository;
import com.growthon.gonggwasa.domain.device.type.DevicePlatform;
import com.growthon.gonggwasa.domain.device.type.DeviceStatus;
import com.growthon.gonggwasa.domain.device.type.PairingKind;
import com.growthon.gonggwasa.domain.device.type.SensorState;
import com.growthon.gonggwasa.domain.realtime.service.DevicePresence;
import com.growthon.gonggwasa.global.exception.CustomException;
import com.growthon.gonggwasa.global.exception.code.CommonErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeviceService {
    public static final String TOKEN_PREFIX = "gdv_";
    static final Duration PAIRING_TTL = Duration.ofMinutes(10);
    static final int MAX_DEVICES = 10;
    // 0/O, 1/I처럼 헷갈리는 글자를 뺀 32글자. 8자리면 약 40비트라 시도 제한과 함께 쓰기에 충분하다.
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;

    public record Pairing(String code, Instant expiresAt) {}
    public record Paired(Device device, String token) {}

    private final DeviceRepository devices;
    private final DevicePairingRepository pairings;
    private final AttemptLimiter limiter;
    private final Clock clock;
    private final Duration onlineWindow;
    private final SecureRandom random = new SecureRandom();
    private final DevicePresence presence;

    public DeviceService(DeviceRepository devices, DevicePairingRepository pairings, AttemptLimiter limiter, Clock clock,
                         @Value("${app.device.online-seconds:90}") long onlineSeconds, DevicePresence presence) {
        this.presence = presence;
        this.devices = devices;
        this.pairings = pairings;
        this.limiter = limiter;
        this.clock = clock;
        this.onlineWindow = Duration.ofSeconds(onlineSeconds);
    }

    /** 웹에서 연결 코드를 만든다. 같은 용도의 새 코드를 만들면 이전 코드는 더 이상 쓸 수 없다. */
    @Transactional
    public Pairing createPairing(Long userId, PairingKind kind) {
        if (devices.countByUserIdAndRevokedAtIsNull(userId) >= MAX_DEVICES) throw new CustomException(DeviceErrorCode.DEVICE_LIMIT_REACHED);
        pairings.deleteAllByUserAndKind(userId, kind);
        pairings.flush();
        Instant now = clock.instant();
        String code;
        do {
            code = generateCode();
        } while (pairings.existsByCodeHash(sha256(code))); // 다른 사용자의 코드와 우연히 겹치면 다시 뽑는다
        Instant expiresAt = now.plus(PAIRING_TTL);
        pairings.save(new DevicePairing(userId, kind, sha256(code), expiresAt, now));
        return new Pairing(format(code), expiresAt);
    }

    /** Helper가 연결 코드로 기기를 등록하고 기기 토큰을 받는다. 토큰은 이때 한 번만 돌려준다. */
    @Transactional
    public Paired confirm(String clientKey, String rawCode, String deviceName, DevicePlatform platform, String helperVersion) {
        limiter.check(clientKey);
        String code = normalize(rawCode);
        Optional<DevicePairing> found = code == null ? Optional.empty() : pairings.findByCodeHash(sha256(code));
        Instant now = clock.instant();
        // 없는 코드·만료·이미 사용은 같은 오류로 응답한다(어떤 경우인지 알려 주지 않는다).
        // 용도가 다른 코드(휴대폰 코드로 PC 등록 등)도 같은 오류로 처리하고, 코드는 소진하지 않는다.
        if (found.isEmpty() || found.get().getKind() != platform.kind() || pairings.claim(found.get().getId(), now) != 1) {
            limiter.recordFailure(clientKey);
            throw new CustomException(DeviceErrorCode.PAIRING_CODE_INVALID);
        }
        return register(found.get().getUserId(), deviceName, platform, helperVersion, now);
    }

    /** 기기를 등록하고 기기 토큰을 만든다(연결 코드·웹 승인 두 경로가 함께 쓴다). 토큰 원문은 반환값에만 있다. */
    Paired register(Long userId, String deviceName, DevicePlatform platform, String helperVersion, Instant now) {
        if (devices.countByUserIdAndRevokedAtIsNull(userId) >= MAX_DEVICES) throw new CustomException(DeviceErrorCode.DEVICE_LIMIT_REACHED);
        String token = TOKEN_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes(32));
        Device d = devices.save(new Device(userId, deviceName.trim(), platform, helperVersion, sha256(token), now));
        return new Paired(d, token);
    }

    @Transactional(readOnly = true)
    public List<Device> list(Long userId) { return devices.findByUserIdAndRevokedAtIsNullOrderByCreatedAtDesc(userId); }

    @Transactional(readOnly = true)
    public Device get(Long userId, Long id) {
        return devices.findByIdAndUserIdAndRevokedAtIsNull(id, userId).orElseThrow(() -> new CustomException(DeviceErrorCode.DEVICE_NOT_FOUND));
    }

    /** 연결 해제: 즉시 토큰이 무효가 된다. */
    @Transactional
    public void revoke(Long userId, Long id) {
        Device d = get(userId, id);
        d.revoke(clock.instant());
        presence.revoked(userId, id, d.getPlatform().name()); // 연결 끊김을 알리고 그 기기가 기다리던 실시간 요청을 풀어 준다
    }

    @Transactional
    public Device heartbeat(Long deviceId, String helperVersion, SensorState sensor, Boolean vibration, Boolean hidden, String siteRead) {
        Device d = devices.findById(deviceId).filter(x -> !x.isRevoked()).orElseThrow(() -> new CustomException(CommonErrorCode.UNAUTHORIZED));
        d.seen(helperVersion, sensor, vibration, hidden, siteRead, clock.instant());
        presence.heartbeat(d.getUserId(), d.getId(), d.getPlatform().name());
        return d;
    }

    @Transactional(readOnly = true)
    public Optional<Device> authenticate(String token) {
        return devices.findByTokenHashAndRevokedAtIsNull(sha256(token));
    }

    /** 사용자의 PC(Helper)가 지금 연결되어 있는지. 휴대폰 화면의 "노트북과 연결되었어요"에 쓴다. */
    @Transactional(readOnly = true)
    public boolean laptopConnected(Long userId) {
        return list(userId).stream().anyMatch(d -> !d.getPlatform().isPhone() && statusOf(d) == DeviceStatus.CONNECTED);
    }

    /** 마지막 Heartbeat가 최근이면 연결됨. 한 번도 못 받았으면 연결 안 됨. */
    public DeviceStatus statusOf(Device d) {
        Instant seen = d.getLastSeenAt();
        return seen != null && !seen.isBefore(clock.instant().minus(onlineWindow)) ? DeviceStatus.CONNECTED : DeviceStatus.DISCONNECTED;
    }

    private String generateCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        return sb.toString();
    }

    private static String format(String code) { return code.substring(0, 4) + "-" + code.substring(4); }

    /** 대소문자·하이픈·공백을 무시한다. 형식이 맞지 않으면 null. */
    private static String normalize(String raw) {
        if (raw == null) return null;
        String c = raw.toUpperCase(Locale.ROOT).replaceAll("[\\s-]", "");
        return c.length() == CODE_LENGTH && c.chars().allMatch(ch -> ALPHABET.indexOf(ch) >= 0) ? c : null;
    }

    private byte[] randomBytes(int n) {
        byte[] b = new byte[n];
        random.nextBytes(b);
        return b;
    }

    static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
