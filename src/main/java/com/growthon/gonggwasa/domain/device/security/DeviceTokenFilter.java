package com.growthon.gonggwasa.domain.device.security;

import com.growthon.gonggwasa.domain.device.service.DeviceService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** `Authorization: Bearer gdv_...` 기기 토큰을 인증한다. 폐기된 기기의 토큰은 인증되지 않아 401이 된다. */
@RequiredArgsConstructor
public class DeviceTokenFilter extends OncePerRequestFilter {
    public static final String AUTHORITY = "ROLE_DEVICE";
    /** 휴대폰 기기: PC Helper보다 훨씬 좁은 권한만 가진다. */
    public static final String PHONE_AUTHORITY = "ROLE_PHONE";
    private static final String BEARER_PREFIX = "Bearer ";

    private final DeviceService deviceService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX + DeviceService.TOKEN_PREFIX)) {
            deviceService.authenticate(header.substring(BEARER_PREFIX.length())).ifPresent(device -> {
                // principal은 사용자 JWT와 같은 userId라서 기존 컨트롤러의 소유권 검사를 그대로 쓴다.
                String authority = device.getPlatform().isPhone() ? PHONE_AUTHORITY : AUTHORITY;
                var authentication = new UsernamePasswordAuthenticationToken(
                        device.getUserId(), null, List.of(new SimpleGrantedAuthority(authority)));
                authentication.setDetails(new DeviceContext.Details(device.getId()));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            });
        }
        chain.doFilter(request, response);
    }
}
