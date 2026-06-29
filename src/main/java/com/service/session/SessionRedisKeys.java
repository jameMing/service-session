package com.service.session;

/**
 * Redis key prefixes for sliding idle session and opaque refresh tokens.
 */
public final class SessionRedisKeys {

    /** Sliding session: {@code session:idle:}{@code userId} */
    public static final String SESSION_IDLE_PREFIX = "session:idle:";

    /** Opaque refresh: {@code refresh:}{@code token} */
    public static final String REFRESH_PREFIX = "refresh:";

    /** Current refresh pointer per user: {@code session:refresh:}{@code userId} */
    public static final String USER_REFRESH_PREFIX = "session:refresh:";

    private SessionRedisKeys() {
    }
}
