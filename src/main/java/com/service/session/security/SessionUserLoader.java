package com.service.session.security;

import org.springframework.security.core.userdetails.UserDetails;

/**
 * Load {@link UserDetails} for JWT subject (user id). Implemented by the host application.
 */
public interface SessionUserLoader {

    UserDetails loadByUserId(long userId);
}
