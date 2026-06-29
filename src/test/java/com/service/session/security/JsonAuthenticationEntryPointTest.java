package com.service.session.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.service.session.props.SessionJwtProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;

import static org.assertj.core.api.Assertions.assertThat;

class JsonAuthenticationEntryPointTest {

    private final SessionJwtProperties props = new SessionJwtProperties();
    private final JsonAuthenticationEntryPoint entryPoint =
            new JsonAuthenticationEntryPoint(new ObjectMapper(), props);

    @Test
    void whenAccessJwtExpiredAttribute_writes419AndBody() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRequestURI("/api/v1/exam/list");
        req.setAttribute(JwtAuthenticationFilter.ATTR_ACCESS_JWT_EXPIRED, Boolean.TRUE);
        MockHttpServletResponse res = new MockHttpServletResponse();

        entryPoint.commence(req, res, new InsufficientAuthenticationException("test"));

        assertThat(res.getStatus()).isEqualTo(419);
        com.fasterxml.jackson.databind.JsonNode n = new ObjectMapper().readTree(res.getContentAsString());
        assertThat(n.get("code").asInt()).isEqualTo(419);
        assertThat(n.get("msg").asText()).isEqualTo("访问令牌已过期");
        assertThat(req.getAttribute(JwtAuthenticationFilter.ATTR_ACCESS_JWT_EXPIRED)).isNull();
    }

    @Test
    void whenNoExpiredAttribute_writes401() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRequestURI("/api/v1/exam/list");
        MockHttpServletResponse res = new MockHttpServletResponse();

        entryPoint.commence(req, res, new InsufficientAuthenticationException("test"));

        assertThat(res.getStatus()).isEqualTo(401);
        assertThat(res.getContentAsString()).contains("\"code\":401");
    }
}
