package com.growthon.gonggwasa.global.config;

import com.growthon.gonggwasa.domain.device.security.DeviceTokenFilter;
import com.growthon.gonggwasa.domain.device.service.DeviceService;
import com.growthon.gonggwasa.global.exception.CustomException;
import com.growthon.gonggwasa.global.exception.code.CommonErrorCode;
import com.growthon.gonggwasa.global.jwt.JwtAuthenticationFilter;
import com.growthon.gonggwasa.global.jwt.JwtProvider;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.util.List;

@Configuration
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain filterChain(
            HttpSecurity http,
            JwtProvider jwtProvider,
            DeviceService deviceService,
            @Qualifier("handlerExceptionResolver")
            HandlerExceptionResolver resolver
    ) throws Exception {

        http
                // 기본 인증 방식 비활성화
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)

                // 인증 전에 CORS 사전 요청 처리
                .cors(Customizer.withDefaults())

                // 세션 사용하지 않음
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // API 접근 권한 설정
                .authorizeHttpRequests(auth -> auth
                        // 롱 폴링 응답이 나갈 때 같은 요청이 다시 디스패치된다. 권한은 처음 요청에서 이미 확인했다.
                        .dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/signup",
                                "/api/auth/login",
                                "/api/auth/refresh",
                                "/api/auth/find-email",
                                "/api/auth/forgot-password",
                                "/api/auth/reset-password/token",
                                "/api/auth/oauth/exchange"
                        ).permitAll()
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/auth/recovery-options",
                                "/api/auth/oauth/providers",
                                "/api/auth/oauth/*/start",
                                "/api/auth/oauth/*/callback",
                                "/api/downloads",
                                "/downloads/{filename}",
                                "/install",
                                "/install.sh",
                                "/install.ps1"
                        ).permitAll()

                        // 기기 등록과 연결 요청은 인증 전에 호출한다. 코드 대입은 서비스에서 시도 횟수로 막는다.
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/device-pairings/confirm",
                                "/api/device-links",
                                "/api/device-links/*/poll"
                        ).permitAll()

                        // 기기 토큰은 아래 API만 쓸 수 있다. DEVICE는 PC Helper, PHONE은 휴대폰이다.
                        .requestMatchers(HttpMethod.POST, "/api/devices/*/heartbeat")
                        .hasAnyAuthority(DeviceTokenFilter.AUTHORITY, DeviceTokenFilter.PHONE_AUTHORITY)
                        .requestMatchers(HttpMethod.GET, "/api/realtime/events", "/api/study-sessions/*")
                        .hasAnyAuthority(
                                JwtAuthenticationFilter.USER_AUTHORITY,
                                DeviceTokenFilter.AUTHORITY,
                                DeviceTokenFilter.PHONE_AUTHORITY
                        )
                        .requestMatchers(HttpMethod.GET, "/api/web-focus", "/api/settings/notifications")
                        .hasAnyAuthority(JwtAuthenticationFilter.USER_AUTHORITY, DeviceTokenFilter.AUTHORITY)
                        .requestMatchers(HttpMethod.GET, "/api/study-prep", "/api/study-sessions")
                        .hasAnyAuthority(JwtAuthenticationFilter.USER_AUTHORITY, DeviceTokenFilter.PHONE_AUTHORITY)
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/study-sessions",
                                "/api/study-sessions/*/pause",
                                "/api/study-sessions/*/resume",
                                "/api/study-sessions/*/complete"
                        )
                        .hasAnyAuthority(JwtAuthenticationFilter.USER_AUTHORITY, DeviceTokenFilter.PHONE_AUTHORITY)
                        // PC Helper가 감지한 활동 기록과 알림 이력을 보내고, AI 판단을 요청한다. 휴대폰 기기 토큰은 쓸 수 없다.
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/study-sessions/*/activities",
                                "/api/study-sessions/*/activities/batch",
                                "/api/study-sessions/*/notifications",
                                "/api/program-judgements",
                                "/api/content-judgements"
                        )
                        .hasAnyAuthority(JwtAuthenticationFilter.USER_AUTHORITY, DeviceTokenFilter.AUTHORITY)
                        // PC Helper가 딴짓 구간을 이어서 기록한다.
                        .requestMatchers(HttpMethod.GET, "/api/study-sessions/*/distraction-episodes")
                        .hasAnyAuthority(JwtAuthenticationFilter.USER_AUTHORITY, DeviceTokenFilter.AUTHORITY)
                        .requestMatchers(HttpMethod.PUT, "/api/study-sessions/*/distraction-episodes/by-key/*")
                        .hasAnyAuthority(JwtAuthenticationFilter.USER_AUTHORITY, DeviceTokenFilter.AUTHORITY)
                        .requestMatchers(HttpMethod.DELETE, "/api/devices/*")
                        .hasAnyAuthority(JwtAuthenticationFilter.USER_AUTHORITY, DeviceTokenFilter.PHONE_AUTHORITY)

                        // 그 밖의 모든 API는 사용자 로그인만 허용한다.
                        .anyRequest()
                        .hasAuthority(JwtAuthenticationFilter.USER_AUTHORITY))

                // 인증 및 인가 예외 처리
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint((request, response, e) ->
                                resolver.resolveException(
                                        request, response, null,
                                        new CustomException(CommonErrorCode.UNAUTHORIZED)
                                ))
                        .accessDeniedHandler((request, response, e) ->
                                resolver.resolveException(
                                        request, response, null,
                                        new CustomException(CommonErrorCode.FORBIDDEN)
                                )))

                // JWT 인증 필터 등록
                .addFilterBefore(
                        new JwtAuthenticationFilter(jwtProvider),
                        UsernamePasswordAuthenticationFilter.class
                )

                // 기기 토큰 인증 필터 등록
                .addFilterAfter(
                        new DeviceTokenFilter(deviceService),
                        JwtAuthenticationFilter.class
                );

        return http.build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins}") List<String> allowedOrigins
    ) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PATCH", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
