package com.ziyuan77.web.config;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.MapSessionRepository;
import org.springframework.session.config.annotation.web.http.EnableSpringHttpSession;
import org.springframework.session.web.http.CookieSerializer;

/**
 * Server side HTTP sessions, mirroring the in-memory session store used by the
 * Flask application.  The cookie value is signed with {@code app.secret-key},
 * which is the direct counterpart of Flask's {@code app.secret_key}.
 */
@Configuration
@EnableSpringHttpSession
public class HttpSessionConfig {

    @Bean
    public MapSessionRepository sessionRepository() {
        MapSessionRepository repository = new MapSessionRepository(new ConcurrentHashMap<>());
        repository.setDefaultMaxInactiveInterval(Duration.ofMinutes(30));
        return repository;
    }

    @Bean
    public CookieSerializer cookieSerializer(AppProperties properties) {
        return new SignedCookieSerializer("session", "/", true, "Lax", properties.getSecretKey());
    }
}
