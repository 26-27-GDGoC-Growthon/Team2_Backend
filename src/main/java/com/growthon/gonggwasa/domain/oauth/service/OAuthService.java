package com.growthon.gonggwasa.domain.oauth.service;

import com.growthon.gonggwasa.domain.auth.dto.TokenResponse;
import com.growthon.gonggwasa.domain.auth.service.AuthService;
import com.growthon.gonggwasa.domain.oauth.client.OAuthClient;
import com.growthon.gonggwasa.domain.oauth.client.OAuthProfile;
import com.growthon.gonggwasa.domain.oauth.entity.OAuthIdentity;
import com.growthon.gonggwasa.domain.oauth.entity.OAuthLoginCode;
import com.growthon.gonggwasa.domain.oauth.exception.code.OAuthErrorCode;
import com.growthon.gonggwasa.domain.oauth.repository.OAuthIdentityRepository;
import com.growthon.gonggwasa.domain.oauth.repository.OAuthLoginCodeRepository;
import com.growthon.gonggwasa.domain.oauth.type.OAuthProvider;
import com.growthon.gonggwasa.domain.settings.entity.NotificationSettings;
import com.growthon.gonggwasa.domain.settings.repository.NotificationSettingsRepository;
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
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 소셜 로그인. 로그인이 끝나면 브라우저 주소에 토큰을 싣지 않고 60초짜리 일회용 코드를 넘긴다.
 *
 * <p>계정은 제공자의 고유 id로만 구분한다. 제공자가 인증한 이메일이 이미 이메일 가입 계정에 있으면 합치지 않고 거절한다.
 * 가입할 때 이메일을 인증하지 않으므로, 남의 이메일로 먼저 가입한 사람과 계정이 섞일 수 있기 때문이다.
 */
@Slf4j
@Service
public class OAuthService {
    private static final Duration CODE_TTL = Duration.ofSeconds(60);
    private static final String DEFAULT_NICKNAME = "공과사사용자";
    private static final int MAX_AVATAR_URL = 500;

    private final List<OAuthClient> clients;
    private final UserRepository userRepository;
    private final OAuthIdentityRepository identityRepository;
    private final OAuthLoginCodeRepository codeRepository;
    private final NotificationSettingsRepository settingsRepository;
    private final AuthService authService;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final String publicBase;
    private final SecureRandom random = new SecureRandom();

    public OAuthService(List<OAuthClient> clients, UserRepository userRepository,
                        OAuthIdentityRepository identityRepository, OAuthLoginCodeRepository codeRepository,
                        NotificationSettingsRepository settingsRepository, AuthService authService,
                        PasswordEncoder passwordEncoder, TransactionTemplate tx, Clock clock,
                        @Value("${app.oauth.public-base}") String publicBase) {
        this.clients = clients;
        this.userRepository = userRepository;
        this.identityRepository = identityRepository;
        this.codeRepository = codeRepository;
        this.settingsRepository = settingsRepository;
        this.authService = authService;
        this.passwordEncoder = passwordEncoder;
        this.tx = tx;
        this.clock = clock;
        this.publicBase = publicBase.replaceAll("/+$", "");
    }

    public String publicBase() {
        return publicBase;
    }

    public List<OAuthProvider> enabledProviders() {
        return clients.stream().filter(OAuthClient::enabled).map(OAuthClient::provider).toList();
    }

    public String newState() {
        return randomToken(24);
    }

    public String authorizeUrl(OAuthProvider provider, String state) {
        return client(provider).authorizeUrl(redirectUri(provider), state);
    }

    /** 인가 코드로 계정을 찾거나 만들고, 일회용 로그인 코드를 돌려준다. */
    public String login(OAuthProvider provider, String authorizationCode) {
        OAuthClient client = client(provider);
        OAuthProfile profile;
        try {
            profile = client.fetchProfile(authorizationCode, redirectUri(provider));
        } catch (Exception e) {
            log.warn("{} 사용자 정보 조회 실패: {}", provider, e.getClass().getSimpleName());
            throw new CustomException(OAuthErrorCode.OAUTH_FAILED, e);
        }
        if (profile.providerUserId() == null || profile.providerUserId().isBlank()) {
            throw new CustomException(OAuthErrorCode.OAUTH_FAILED);
        }
        try {
            return tx.execute(status -> issueCode(findOrCreate(provider, profile)));
        } catch (DataIntegrityViolationException e) {
            // 같은 소셜 계정의 첫 로그인이 동시에 들어온 경우: 먼저 만들어진 계정으로 다시 진행한다.
            return tx.execute(status -> issueCode(findOrCreate(provider, profile)));
        }
    }

    /** 일회용 코드를 토큰으로 바꾼다. 없거나, 만료됐거나, 이미 쓴 코드는 모두 같은 오류다. */
    @Transactional
    public TokenResponse exchange(String rawCode) {
        OAuthLoginCode code = codeRepository.findByCodeHash(sha256(rawCode))
                .orElseThrow(() -> new CustomException(OAuthErrorCode.OAUTH_FAILED));
        if (codeRepository.consume(code.getId(), clock.instant()) != 1) {
            throw new CustomException(OAuthErrorCode.OAUTH_FAILED);
        }
        return authService.issueTokens(code.getUser());
    }

    private OAuthClient client(OAuthProvider provider) {
        return clients.stream().filter(c -> c.provider() == provider && c.enabled()).findFirst()
                .orElseThrow(() -> new CustomException(OAuthErrorCode.OAUTH_PROVIDER_DISABLED));
    }

    /** 각 제공자의 개발자 콘솔에 등록해야 하는 주소 */
    private String redirectUri(OAuthProvider provider) {
        return publicBase + "/api/auth/oauth/" + provider.path() + "/callback";
    }

    private User findOrCreate(OAuthProvider provider, OAuthProfile profile) {
        Instant now = clock.instant();
        String avatarUrl = safeUrl(profile.pictureUrl());
        Optional<OAuthIdentity> identity =
                identityRepository.findByProviderAndProviderUserId(provider, profile.providerUserId());
        if (identity.isPresent()) {
            User user = identity.get().getUser();
            // 제공자가 사진을 주지 않으면 기존 사진을 지우지 않는다.
            if (avatarUrl != null && !avatarUrl.equals(user.getAvatarUrl())) {
                user.changeAvatar(avatarUrl, now);
            }
            return user;
        }

        String verifiedEmail = profile.emailVerified() && profile.email() != null && !profile.email().isBlank()
                ? profile.email().strip().toLowerCase(Locale.ROOT) : null;
        if (verifiedEmail != null && userRepository.existsByEmail(verifiedEmail)) {
            throw new CustomException(OAuthErrorCode.OAUTH_EMAIL_IN_USE);
        }
        String email = verifiedEmail != null ? verifiedEmail
                : provider.path() + "-" + profile.providerUserId() + User.SOCIAL_EMAIL_SUFFIX;
        // 비밀번호로는 로그인할 수 없도록 아무도 모르는 값을 넣는다.
        User user = new User(email, passwordEncoder.encode(randomToken(48)), nickname(profile.nickname()), now);
        user.changeAvatar(avatarUrl, now);
        userRepository.saveAndFlush(user);
        identityRepository.saveAndFlush(
                new OAuthIdentity(user, provider, profile.providerUserId(), profile.email(), now));
        // 가입 화면을 거치지 않으므로 로그인 직후 AI 판단 동의 화면을 한 번 보여 준다. 동의는 꺼진 채로 시작한다.
        NotificationSettings settings = new NotificationSettings(user.getId(), now);
        settings.markConsentPending();
        settingsRepository.save(settings);
        return user;
    }

    private String issueCode(User user) {
        String raw = randomToken(48);
        codeRepository.save(new OAuthLoginCode(sha256(raw), user, clock.instant().plus(CODE_TTL)));
        return raw;
    }

    private String randomToken(int size) {
        byte[] bytes = new byte[size];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** https 주소이고 공백이나 꺾쇠 같은 문자가 없을 때만 받는다. */
    static String safeUrl(String url) {
        if (url == null || url.length() > MAX_AVATAR_URL || !url.matches("https://[^\\s\\p{Cntrl}\"<>]+")) {
            return null;
        }
        return url;
    }

    /** 닉네임 규칙(한글·영문·숫자 2~50자)에 맞게 다듬는다. */
    static String nickname(String raw) {
        String cleaned = raw == null ? "" : raw.replaceAll("[^가-힣a-zA-Z0-9]", "");
        if (cleaned.length() < 2) {
            return DEFAULT_NICKNAME;
        }
        return cleaned.substring(0, Math.min(50, cleaned.length()));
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
