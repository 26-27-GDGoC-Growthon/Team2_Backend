package com.growthon.gonggwasa.domain.auth.service;

import com.growthon.gonggwasa.domain.auth.dto.ResetPasswordRequest;
import com.growthon.gonggwasa.domain.auth.entity.PasswordResetToken;
import com.growthon.gonggwasa.domain.auth.exception.code.AuthErrorCode;
import com.growthon.gonggwasa.domain.auth.repository.PasswordResetTokenRepository;
import com.growthon.gonggwasa.domain.device.service.AttemptLimiter;
import com.growthon.gonggwasa.domain.user.entity.User;
import com.growthon.gonggwasa.domain.user.repository.UserRepository;
import com.growthon.gonggwasa.global.exception.CustomException;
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
import java.util.concurrent.CompletableFuture;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 로그인 전 이메일 찾기와 비밀번호 재설정 */
@Service
public class AccountRecoveryService {
    private static final Duration TOKEN_TTL = Duration.ofMinutes(30);

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AttemptLimiter limiter;
    private final ResetMailer mailer;
    private final Clock clock;
    private final String linkBase;
    private final SecureRandom random = new SecureRandom();

    public AccountRecoveryService(UserRepository userRepository, PasswordResetTokenRepository tokenRepository,
                                  PasswordEncoder passwordEncoder, AttemptLimiter limiter, ResetMailer mailer,
                                  Clock clock, @Value("${app.mail.link-base}") String linkBase) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.limiter = limiter;
        this.mailer = mailer;
        this.clock = clock;
        this.linkBase = linkBase.replaceAll("/+$", "");
    }

    public boolean mailEnabled() {
        return mailer.enabled();
    }

    /** 닉네임으로 가입한 이메일을 찾아 일부를 가려서 돌려준다. */
    public List<String> findEmails(String clientAddress, String nickname) {
        String key = "find-email|" + clientAddress;
        limiter.check(key);
        limiter.recordFailure(key);
        return userRepository.findTop20ByNicknameOrderByIdAsc(nickname.strip()).stream()
                .filter(user -> !user.isSocialOnly())
                .map(user -> mask(user.getEmail()))
                .toList();
    }

    /** 재설정 링크를 메일로 보낸다. 가입 여부가 드러나지 않도록 계정이 없어도 같은 응답을 준다. */
    public void sendResetLink(String clientAddress, String rawEmail) {
        if (!mailer.enabled()) {
            throw new CustomException(AuthErrorCode.MAIL_DISABLED);
        }
        String email = rawEmail.toLowerCase(Locale.ROOT);
        // 메일이 반복해서 나가지 않도록 성공 여부와 상관없이 요청 횟수를 센다.
        for (String key : List.of("forgot|" + email, "forgot-ip|" + clientAddress)) {
            limiter.check(key);
            limiter.recordFailure(key);
        }
        userRepository.findByEmail(email).filter(user -> !user.isSocialOnly()).ifPresent(user -> {
            byte[] raw = new byte[32];
            random.nextBytes(raw);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
            tokenRepository.save(new PasswordResetToken(sha256(token), user, clock.instant().plus(TOKEN_TTL)));
            String link = linkBase + "/reset-password?token=" + token;
            // 응답 시간으로 계정 유무가 드러나지 않게 따로 보낸다.
            CompletableFuture.runAsync(() ->
                    mailer.sendResetLink(user.getEmail(), user.getNickname(), link, TOKEN_TTL.toMinutes()));
        });
    }

    /** 메일 링크의 토큰으로 새 비밀번호를 정한다. 같은 사용자의 다른 링크도 함께 무효가 된다. */
    @Transactional
    public void resetPassword(String clientAddress, ResetPasswordRequest request) {
        String key = "reset-ip|" + clientAddress;
        limiter.check(key);
        String hash = sha256(request.token().strip());
        Instant now = clock.instant();
        PasswordResetToken token = tokenRepository.findByTokenHash(hash).orElse(null);
        if (token == null || tokenRepository.consume(hash, now) != 1) {
            limiter.recordFailure(key);
            throw new CustomException(AuthErrorCode.RESET_LINK_INVALID);
        }
        User user = token.getUser();
        user.changePassword(passwordEncoder.encode(request.newPassword()), now);
        tokenRepository.invalidateAll(user.getId(), now);
    }

    static String mask(String email) {
        int at = email.indexOf('@');
        return email.substring(0, Math.min(2, at)) + "***" + email.substring(at);
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
