package com.service.session;

import lombok.Builder;
import lombok.Value;

/** After successful opaque refresh rotation (Redis only); host issues access JWT. */
@Value
@Builder
public class RefreshRotationResult {
    long userId;
    String refreshToken;
}
