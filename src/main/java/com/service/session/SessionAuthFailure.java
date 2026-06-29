package com.service.session;

/**
 * Failure reason for refresh / session operations.
 */
public enum SessionAuthFailure {
    REFRESH_BLANK,
    REFRESH_INVALID_OR_EXPIRED,
    REFRESH_MISMATCH,
    IDLE_TIMEOUT
}
