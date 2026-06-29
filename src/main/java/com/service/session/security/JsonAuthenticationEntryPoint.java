package com.service.session.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.service.session.props.SessionJwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * JSON responses for API paths; HTTP 419 when {@link JwtAuthenticationFilter#ATTR_ACCESS_JWT_EXPIRED} is set.
 */
@RequiredArgsConstructor
public class JsonAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;
    private final SessionJwtProperties jwtProperties;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
            throws IOException {
        String uri = request.getRequestURI();
        String prefix = jwtProperties.getApiJsonUriPrefix();
        if (prefix != null && uri != null && uri.startsWith(prefix)
                && Boolean.TRUE.equals(request.getAttribute(JwtAuthenticationFilter.ATTR_ACCESS_JWT_EXPIRED))) {
            request.removeAttribute(JwtAuthenticationFilter.ATTR_ACCESS_JWT_EXPIRED);
            response.setStatus(jwtProperties.getAccessTokenExpiredHttpStatus());
            response.setCharacterEncoding("UTF-8");
            response.setContentType("application/json;charset=UTF-8");
            objectMapper.writeValue(response.getWriter(), failBody(jwtProperties.getAccessTokenExpiredHttpStatus(),
                    jwtProperties.getAccessExpiredJsonMessage()));
            return;
        }

        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        if (prefix != null && uri != null && uri.startsWith(prefix)) {
            response.setCharacterEncoding("UTF-8");
            response.setContentType("application/json;charset=UTF-8");
            objectMapper.writeValue(response.getWriter(),
                    failBody(HttpServletResponse.SC_UNAUTHORIZED, jwtProperties.getUnauthorizedJsonMessage()));
        }
    }

    private static Map<String, Object> failBody(int code, String msg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", code);
        m.put("msg", msg);
        m.put("timestamp", System.currentTimeMillis());
        return m;
    }
}
