package com.bjzxyy.bed.security;

import com.bjzxyy.bed.config.HospitalClock;
import com.bjzxyy.bed.domain.SysUser;
import com.bjzxyy.bed.mapper.SysUserMapper;
import com.bjzxyy.bed.service.ConfigService;
import com.bjzxyy.bed.service.UserDirectory;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class AuthFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UserDirectory userDirectory;
    private final SysUserMapper userMapper;
    private final ConfigService configService;
    private final HospitalClock clock;
    private final ObjectMapper objectMapper;

    public AuthFilter(JwtService jwtService, UserDirectory userDirectory, SysUserMapper userMapper,
                      ConfigService configService, HospitalClock clock, ObjectMapper objectMapper) {
        this.jwtService = jwtService;
        this.userDirectory = userDirectory;
        this.userMapper = userMapper;
        this.configService = configService;
        this.clock = clock;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws java.io.IOException, jakarta.servlet.ServletException {
        String path = request.getRequestURI();
        if (isOpen(path)) {
            chain.doFilter(request, response);
            return;
        }
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            chain.doFilter(request, response);
            return;
        }
        try {
            Claims claims = jwtService.parse(header.substring(7).trim());
            Number uidValue = claims.get("uid", Number.class);
            Number versionValue = claims.get("sv", Number.class);
            if (uidValue == null || versionValue == null) {
                write(response, 401, "UNAUTHORIZED", "登录已失效");
                return;
            }
            AuthUser loaded = userDirectory.load(uidValue.longValue(), request.getRemoteAddr());
            if (loaded == null || !loaded.enabled() || loaded.sessionVersion() != versionValue.intValue()) {
                write(response, 401, "UNAUTHORIZED", "登录已失效");
                return;
            }
            SysUser fresh = userMapper.selectById(loaded.id());
            int idleMinutes = configService.number("security.session.idleMinutes", 30);
            LocalDateTime now = clock.now();
            if (fresh.getLastActiveAt() != null && fresh.getLastActiveAt().plusMinutes(idleMinutes).isBefore(now)) {
                write(response, 401, "IDLE_TIMEOUT", "空闲超时，请重新登录");
                return;
            }
            if (loaded.mustChangePassword() && !allowedDuringPasswordChange(request.getMethod(), path)) {
                write(response, 403, "MUST_CHANGE_PASSWORD", "首次登录或重置后必须修改密码");
                return;
            }
            if (fresh.getLastActiveAt() == null || fresh.getLastActiveAt().plusSeconds(60).isBefore(now)) {
                userMapper.update(null, com.baomidou.mybatisplus.core.toolkit.Wrappers.<SysUser>lambdaUpdate()
                        .eq(SysUser::getId, fresh.getId())
                        .set(SysUser::getLastActiveAt, now));
            }
            AuthContext.set(loaded);
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(loaded, null, List.of()));
            chain.doFilter(request, response);
        } catch (JwtException | IllegalArgumentException ex) {
            write(response, 401, "UNAUTHORIZED", "登录已失效");
        } finally {
            AuthContext.clear();
            SecurityContextHolder.clearContext();
        }
    }

    private boolean isOpen(String path) {
        return "/api/auth/login".equals(path) || "/api/health".equals(path)
                || path.startsWith("/swagger-ui") || path.startsWith("/v3/api-docs")
                || path.startsWith("/ws/");
    }

    private boolean allowedDuringPasswordChange(String method, String path) {
        if ("/api/auth/me".equals(path) || "/api/auth/session-policy".equals(path)) {
            return "GET".equals(method);
        }
        return "POST".equals(method) && ("/api/auth/change-password".equals(path) || "/api/auth/logout".equals(path));
    }

    private void write(HttpServletResponse response, int status, String error, String message) throws java.io.IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), Map.of("code", status, "error", error, "message", message));
    }
}
