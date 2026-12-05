package com.ziyuan77.web.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Wires the admin check to {@link AdminRequired} annotated handlers and logs
 * every request/response like the {@code before_request} / {@code after_request}
 * hooks of the Flask application did.
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private static final Logger log = LoggerFactory.getLogger(WebMvcConfig.class);

    private final AdminAuthInterceptor adminAuthInterceptor;

    public WebMvcConfig(AdminAuthInterceptor adminAuthInterceptor) {
        this.adminAuthInterceptor = adminAuthInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new RequestLoggingInterceptor()).order(0);
        registry.addInterceptor(adminAuthInterceptor)
                .addPathPatterns(
                        "/admin", "/admin/gomoku", "/admin/system", "/admin/logs",
                        "/admin/feedback", "/admin/daily", "/admin/users",
                        "/api/admin/gomoku/**", "/api/admin/system/**", "/api/admin/logs",
                        "/api/admin/feedback", "/api/admin/users")
                .order(1);
    }

    /**
     * The browser assets live under {@code /static/**} because that is the URL
     * space the Flask application exposed (and every template references).
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/static/**")
                .addResourceLocations("classpath:/static/")
                .setCacheControl(CacheControl.noCache());
    }

    static class RequestLoggingInterceptor implements org.springframework.web.servlet.HandlerInterceptor {

        @Override
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                                 Object handler) {
            log.debug("Received request: {} {}", request.getMethod(), request.getRequestURI());
            return true;
        }

        @Override
        public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                    Object handler, Exception ex) {
            log.debug("Response status: {}", response.getStatus());
        }
    }
}
