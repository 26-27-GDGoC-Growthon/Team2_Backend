package com.growthon.gonggwasa.domain.oauth.controller;

import com.growthon.gonggwasa.domain.auth.dto.TokenResponse;
import com.growthon.gonggwasa.domain.device.service.AttemptLimiter;
import com.growthon.gonggwasa.domain.oauth.dto.OAuthExchangeRequest;
import com.growthon.gonggwasa.domain.oauth.dto.OAuthProviderResponse;
import com.growthon.gonggwasa.domain.oauth.exception.code.OAuthErrorCode;
import com.growthon.gonggwasa.domain.oauth.service.OAuthService;
import com.growthon.gonggwasa.domain.oauth.type.OAuthProvider;
import com.growthon.gonggwasa.global.exception.CustomException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 소셜 로그인. 브라우저가 start로 이동 → 제공자 로그인 → callback → 웹의 /oauth/callback?code=...으로 돌아가고,
 * 웹이 exchange로 일회용 코드를 토큰으로 바꾼다.
 */
@RestController
@RequestMapping("/api/auth/oauth")
@RequiredArgsConstructor
public class OAuthController {
    private static final String STATE_COOKIE = "gg_oauth_state";

    private final OAuthService service;
    private final AttemptLimiter limiter;

    /** 로그인 화면에 보여 줄, 켜져 있는 제공자 */
    @GetMapping("/providers")
    public List<OAuthProviderResponse> providers() {
        return service.enabledProviders().stream().map(p -> new OAuthProviderResponse(p.path())).toList();
    }

    @GetMapping("/{provider}/start")
    public ResponseEntity<Void> start(@PathVariable String provider) {
        OAuthProvider p = find(provider);
        String state = service.newState();
        return redirect(service.authorizeUrl(p, state), stateCookie(p.path() + ":" + state, Duration.ofMinutes(10)));
    }

    @GetMapping("/{provider}/callback")
    public ResponseEntity<Void> callback(
            @PathVariable String provider,
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            @CookieValue(name = STATE_COOKIE, required = false) String cookie
    ) {
        String result;
        try {
            OAuthProvider p = find(provider);
            if (error != null) {
                throw new CustomException(OAuthErrorCode.OAUTH_CANCELLED);
            }
            // 이 브라우저에서 시작한 로그인인지 확인한다.
            if (code == null || code.isBlank() || !matches(cookie, p.path() + ":" + state)) {
                throw new CustomException(OAuthErrorCode.OAUTH_FAILED);
            }
            result = "code=" + service.login(p, code);
        } catch (CustomException e) {
            // 웹이 이 이름으로 안내 문구를 고른다.
            result = "error=" + e.getErrorCode();
        }
        return redirect(service.publicBase() + "/oauth/callback?" + result, stateCookie("", Duration.ZERO));
    }

    @PostMapping("/exchange")
    public TokenResponse exchange(@Valid @RequestBody OAuthExchangeRequest request, HttpServletRequest http) {
        String key = "oauth|" + http.getRemoteAddr();
        limiter.check(key);
        try {
            return service.exchange(request.code());
        } catch (CustomException e) {
            limiter.recordFailure(key);
            throw e;
        }
    }

    private static OAuthProvider find(String path) {
        return OAuthProvider.fromPath(path)
                .orElseThrow(() -> new CustomException(OAuthErrorCode.OAUTH_PROVIDER_DISABLED));
    }

    private static ResponseEntity<Void> redirect(String url, ResponseCookie cookie) {
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(url))
                .header(HttpHeaders.SET_COOKIE, cookie.toString()).build();
    }

    private static boolean matches(String cookie, String expected) {
        return cookie != null && MessageDigest.isEqual(
                cookie.getBytes(StandardCharsets.UTF_8), expected.getBytes(StandardCharsets.UTF_8));
    }

    private ResponseCookie stateCookie(String value, Duration maxAge) {
        return ResponseCookie.from(STATE_COOKIE, value).httpOnly(true)
                .secure(service.publicBase().startsWith("https://"))
                .sameSite("Lax").path("/api/auth/oauth").maxAge(maxAge).build();
    }
}
