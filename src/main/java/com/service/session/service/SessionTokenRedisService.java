package com.service.session.service;

import com.service.session.RefreshRotationResult;
import com.service.session.SessionAuthException;
import com.service.session.SessionAuthFailure;
import com.service.session.SessionRedisKeys;
import com.service.session.props.SessionJwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.util.StringUtils;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Redis-backed refresh rotation and sliding {@code session:idle} binding.
 */
@RequiredArgsConstructor
public class SessionTokenRedisService {

    private final StringRedisTemplate stringRedisTemplate;
    private final SessionJwtProperties jwtProperties;

    public String newRefreshOpaque() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    public void revokeRefreshOnly(long userId) {
        String userRef = SessionRedisKeys.USER_REFRESH_PREFIX + userId;
        String oldOp = stringRedisTemplate.opsForValue().get(userRef);
        if (StringUtils.hasText(oldOp)) {
            stringRedisTemplate.delete(SessionRedisKeys.REFRESH_PREFIX + oldOp);
        }
        stringRedisTemplate.delete(userRef);
    }

    public void bindSlidingSession(long userId, String refreshOpaque) {
        int idleMin = Math.max(1, jwtProperties.getSessionIdleMinutes());
        String millis = String.valueOf(System.currentTimeMillis());
        String idleKey = SessionRedisKeys.SESSION_IDLE_PREFIX + userId;
        String refreshKey = SessionRedisKeys.REFRESH_PREFIX + refreshOpaque;
        String userRef = SessionRedisKeys.USER_REFRESH_PREFIX + userId;
        stringRedisTemplate.opsForValue().set(idleKey, millis, idleMin, TimeUnit.MINUTES);
        stringRedisTemplate.opsForValue().set(refreshKey, String.valueOf(userId), idleMin, TimeUnit.MINUTES);
        stringRedisTemplate.opsForValue().set(userRef, refreshOpaque, idleMin, TimeUnit.MINUTES);
    }

    public void clearServerSession(long userId) {
        revokeRefreshOnly(userId);
        stringRedisTemplate.delete(SessionRedisKeys.SESSION_IDLE_PREFIX + userId);
    }

    /**
     * Validates opaque refresh and idle key, rotates refresh in Redis; host loads user and signs access JWT.
     */
    public RefreshRotationResult rotateRefresh(String refreshToken) {
        if (!StringUtils.hasText(refreshToken)) {
            throw new SessionAuthException(SessionAuthFailure.REFRESH_BLANK);
        }
        String opaque = refreshToken.trim();
        String refreshKey = SessionRedisKeys.REFRESH_PREFIX + opaque;
        String userIdStr = stringRedisTemplate.opsForValue().get(refreshKey);
        if (userIdStr == null) {
            throw new SessionAuthException(SessionAuthFailure.REFRESH_INVALID_OR_EXPIRED);
        }
        long userId;
        try {
            userId = Long.parseLong(userIdStr);
        } catch (NumberFormatException e) {
            throw new SessionAuthException(SessionAuthFailure.REFRESH_INVALID_OR_EXPIRED);
        }
        String userRefreshKey = SessionRedisKeys.USER_REFRESH_PREFIX + userId;
        String bound = stringRedisTemplate.opsForValue().get(userRefreshKey);
        if (!opaque.equals(bound)) {
            throw new SessionAuthException(SessionAuthFailure.REFRESH_MISMATCH);
        }
        String idleKey = SessionRedisKeys.SESSION_IDLE_PREFIX + userId;
        if (stringRedisTemplate.opsForValue().get(idleKey) == null) {
            throw new SessionAuthException(SessionAuthFailure.IDLE_TIMEOUT);
        }
        stringRedisTemplate.delete(refreshKey);
        stringRedisTemplate.delete(userRefreshKey);
        String newOpaque = newRefreshOpaque();
        bindSlidingSession(userId, newOpaque);
        return RefreshRotationResult.builder()
                .userId(userId)
                .refreshToken(newOpaque)
                .build();
    }
}
