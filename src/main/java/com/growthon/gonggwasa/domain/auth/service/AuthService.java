package com.growthon.gonggwasa.domain.auth.service;

import com.growthon.gonggwasa.domain.auth.dto.LoginRequest;
import com.growthon.gonggwasa.domain.auth.dto.RefreshRequest;
import com.growthon.gonggwasa.domain.auth.dto.SignupRequest;
import com.growthon.gonggwasa.domain.auth.dto.TokenResponse;
import com.growthon.gonggwasa.domain.auth.exception.code.AuthErrorCode;
import com.growthon.gonggwasa.domain.settings.entity.NotificationSettings;
import com.growthon.gonggwasa.domain.settings.repository.NotificationSettingsRepository;
import com.growthon.gonggwasa.domain.user.entity.User;
import com.growthon.gonggwasa.domain.user.exception.code.UserErrorCode;
import com.growthon.gonggwasa.domain.user.repository.UserRepository;
import com.growthon.gonggwasa.global.exception.CustomException;
import com.growthon.gonggwasa.global.jwt.JwtProvider;
import com.growthon.gonggwasa.global.jwt.JwtProvider.TokenType;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AuthService {
    private final UserRepository userRepository;
    private final NotificationSettingsRepository settingsRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    // 없는 이메일로 로그인해도 해시 비교를 한 번 수행해 응답 시간 차이를 줄인다.
    private final String dummyHash;

    public AuthService(UserRepository userRepository, NotificationSettingsRepository settingsRepository,
                       PasswordEncoder passwordEncoder, JwtProvider jwtProvider) {
        this.userRepository = userRepository;
        this.settingsRepository = settingsRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtProvider = jwtProvider;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Transactional
    public TokenResponse signup(SignupRequest request) {
        String email = normalize(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new CustomException(UserErrorCode.DUPLICATE_EMAIL);
        }
        try {
            User user = userRepository.saveAndFlush(new User(
                    email,
                    passwordEncoder.encode(request.password()),
                    request.nickname(),
                    Instant.now()));
            saveConsent(user, request);
            return issueTokens(user);
        } catch (DataIntegrityViolationException e) {
            // 동시에 같은 이메일로 가입하면 unique 제약에서 걸린다.
            throw new CustomException(UserErrorCode.DUPLICATE_EMAIL, e);
        }
    }

    private void saveConsent(User user, SignupRequest request) {
        // 페이지 제목 판단은 프로그램 이름 판단에 동의한 경우에만 쓸 수 있다.
        if (!Boolean.TRUE.equals(request.programCheckConsent())) {
            return;
        }
        Instant now = Instant.now();
        NotificationSettings settings = new NotificationSettings(user.getId(), now);
        settings.changeProgramCheckConsent(true, now);
        settings.changeContentCheckConsent(Boolean.TRUE.equals(request.contentCheckConsent()), now);
        settingsRepository.save(settings);
    }

    public TokenResponse login(LoginRequest request) {
        Optional<User> found = userRepository.findByEmail(normalize(request.email()));
        String hash = found.map(User::getPasswordHash).orElse(dummyHash);
        boolean matches = passwordEncoder.matches(request.password(), hash);
        if (found.isEmpty() || !matches) {
            throw new CustomException(AuthErrorCode.INVALID_CREDENTIALS);
        }
        return issueTokens(found.get());
    }

    public TokenResponse refresh(RefreshRequest request) {
        Long userId = jwtProvider.verify(request.refreshToken(), TokenType.REFRESH);
        if (userId == null) {
            throw new CustomException(AuthErrorCode.INVALID_TOKEN);
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(AuthErrorCode.INVALID_TOKEN));
        return issueTokens(user);
    }

    public TokenResponse issueTokens(User user) {
        return TokenResponse.of(
                jwtProvider.issue(user.getId(), TokenType.ACCESS),
                jwtProvider.issue(user.getId(), TokenType.REFRESH),
                jwtProvider.accessTtlSeconds(),
                user);
    }

    private String normalize(String email) {
        return email.toLowerCase(Locale.ROOT);
    }
}
