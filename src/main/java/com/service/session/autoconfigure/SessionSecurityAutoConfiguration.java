package com.service.session.autoconfigure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.service.session.jwt.JwtTokenProvider;
import com.service.session.props.SessionJwtProperties;
import com.service.session.security.JsonAuthenticationEntryPoint;
import com.service.session.security.JwtAuthenticationFilter;
import com.service.session.security.SessionUserLoader;
import com.service.session.service.SessionTokenRedisService;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SessionJwtProperties.class)
@ConditionalOnClass(name = "org.springframework.security.config.annotation.web.configuration.EnableWebSecurity")
@AutoConfigureAfter({RedisAutoConfiguration.class, JacksonAutoConfiguration.class})
public class SessionSecurityAutoConfiguration {

    @Bean
    public JwtTokenProvider jwtTokenProvider(SessionJwtProperties jwtProperties) {
        return new JwtTokenProvider(jwtProperties);
    }

    @Bean
    @ConditionalOnBean(StringRedisTemplate.class)
    public SessionTokenRedisService sessionTokenRedisService(StringRedisTemplate stringRedisTemplate,
            SessionJwtProperties jwtProperties) {
        return new SessionTokenRedisService(stringRedisTemplate, jwtProperties);
    }

    @Bean
    @ConditionalOnBean({StringRedisTemplate.class, SessionUserLoader.class, JwtTokenProvider.class})
    public JwtAuthenticationFilter jwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider,
            SessionUserLoader sessionUserLoader, StringRedisTemplate stringRedisTemplate,
            SessionJwtProperties jwtProperties) {
        return new JwtAuthenticationFilter(jwtTokenProvider, sessionUserLoader, stringRedisTemplate, jwtProperties);
    }

    @Bean
    public JsonAuthenticationEntryPoint jsonAuthenticationEntryPoint(ObjectMapper objectMapper,
            SessionJwtProperties jwtProperties) {
        return new JsonAuthenticationEntryPoint(objectMapper, jwtProperties);
    }
}
