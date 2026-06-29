package com.service.session.security;

import com.service.session.jwt.JwtTokenProvider;
import com.service.session.props.SessionJwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

import com.service.session.SessionRedisKeys;

/**
 * Parses Bearer JWT, validates Redis sliding idle, loads {@link UserDetails}, sets security context.
 */
@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String HEADER = "Authorization";
    public static final String PREFIX = "Bearer ";

    /**
     * Request attribute when access JWT is expired only (HTTP 419 path).
     */
    public static final String ATTR_ACCESS_JWT_EXPIRED = JwtAuthenticationFilter.class.getName() + ".ACCESS_JWT_EXPIRED";

    private final JwtTokenProvider jwtTokenProvider;
    private final SessionUserLoader sessionUserLoader;
    private final StringRedisTemplate stringRedisTemplate;
    private final SessionJwtProperties jwtProperties;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String header = request.getHeader(HEADER);
            if (StringUtils.hasText(header) && header.startsWith(PREFIX)) {
                String token = header.substring(PREFIX.length()).trim();
                if (StringUtils.hasText(token)) {
                    try {
                        Claims claims = jwtTokenProvider.parse(token);
                        long userId = Long.parseLong(claims.getSubject());
                        String idleKey = SessionRedisKeys.SESSION_IDLE_PREFIX + userId;
                        String last = stringRedisTemplate.opsForValue().get(idleKey);
                        if (last == null) {
                            log.warn("JWT authentication rejected: missing Redis session key={} uri={}", idleKey,
                                    request.getRequestURI());
                        } else {
                            int idleMin = Math.max(1, jwtProperties.getSessionIdleMinutes());
                            stringRedisTemplate.opsForValue().set(idleKey, String.valueOf(System.currentTimeMillis()),
                                    idleMin, TimeUnit.MINUTES);
                            UserDetails user = sessionUserLoader.loadByUserId(userId);
                            if (user == null) {
                                log.warn("JWT authentication rejected: user not found userId={} uri={}", userId,
                                        request.getRequestURI());
                            } else {
                                UsernamePasswordAuthenticationToken auth =
                                        new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                                auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                                SecurityContextHolder.getContext().setAuthentication(auth);
                                LoginUserHolder.setUserId(userId);
                            }
                        }
                    } catch (NumberFormatException e) {
                        log.warn("JWT authentication failed: invalid subject in token uri={} msg={}",
                                request.getRequestURI(), e.getMessage());
                    } catch (Exception e) {
                        if (isAccessJwtExpired(e)) {
                            request.setAttribute(ATTR_ACCESS_JWT_EXPIRED, Boolean.TRUE);
                        }
                        log.warn("JWT authentication failed: {} uri={} msg={}", e.getClass().getSimpleName(),
                                request.getRequestURI(), e.getMessage());
                    }
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            LoginUserHolder.clear();
        }
    }

    private static boolean isAccessJwtExpired(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof ExpiredJwtException) {
                return true;
            }
        }
        return false;
    }
}
