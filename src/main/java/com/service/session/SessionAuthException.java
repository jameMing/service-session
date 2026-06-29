package com.service.session;

import lombok.Getter;

@Getter
public class SessionAuthException extends RuntimeException {

    private final SessionAuthFailure failure;

    public SessionAuthException(SessionAuthFailure failure) {
        super(failure.name());
        this.failure = failure;
    }
}
