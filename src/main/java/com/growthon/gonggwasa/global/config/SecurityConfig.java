package com.growthon.gonggwasa.global.config;

import com.growthon.gonggwasa.global.exception.CustomException;
import com.growthon.gonggwasa.global.exception.code.CommonErrorCode;
import com.growthon.gonggwasa.global.jwt.JwtAuthenticationFilter;
import com.growthon.gonggwasa.global.jwt.JwtProvider;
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
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/signup",
                                "/api/auth/login",
                                "/api/auth/refresh"
                        ).permitAll()
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/downloads",
                                "/downloads/{filename}",
                                "/install",
                                "/install.sh",
                                "/install.ps1"
                        ).permitAll()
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
