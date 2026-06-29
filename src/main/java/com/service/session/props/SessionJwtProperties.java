package com.service.session.props;

import lombok.AccessLevel;
import lombok.Data;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Binds {@code spring.application.jwt.*}.
 */
@Data
@ConfigurationProperties(prefix = "spring.application.jwt")
public class SessionJwtProperties {

    private String secret = "change-me";

    /** Access JWT TTL (minutes). */
    private int accessExpireMinutes = 10;

    /** Sliding idle TTL for Redis session + refresh (minutes). */
    private int sessionIdleMinutes = 30;

    /**
     * Legacy: {@code spring.application.jwt.expire-minutes} maps to {@link #sessionIdleMinutes}.
     */
    @Setter(AccessLevel.NONE)
    @Deprecated
    private int expireMinutes;

    public void setExpireMinutes(int expireMinutes) {
        this.expireMinutes = expireMinutes;
        if (expireMinutes > 0) {
            this.sessionIdleMinutes = expireMinutes;
        }
    }

    /** Only JSON error body is written when URI starts with this prefix (e.g. {@code /api/v1/}). */
    private String apiJsonUriPrefix = "/api/v1/";

    /** HTTP status for access JWT expired (default 419). */
    private int accessTokenExpiredHttpStatus = 419;

    private String accessExpiredJsonMessage = "访问令牌已过期";

    private String unauthorizedJsonMessage = "认证失败，登录状态异常";
}
