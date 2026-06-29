package com.service.session.security;

/**
 * Current request user id (set by JWT filter).
 */
public final class LoginUserHolder {

    private static final ThreadLocal<Long> USER_ID = new ThreadLocal<>();

    private LoginUserHolder() {
    }

    public static void setUserId(Long userId) {
        USER_ID.set(userId);
    }

    public static Long getUserIdOrNull() {
        return USER_ID.get();
    }

    public static Long requireUserId() {
        Long id = USER_ID.get();
        if (id == null) {
            throw new IllegalStateException("未登录");
        }
        return id;
    }

    public static void clear() {
        USER_ID.remove();
    }
}
