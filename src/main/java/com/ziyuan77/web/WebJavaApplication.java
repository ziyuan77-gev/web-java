package com.ziyuan77.web;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Application entry point of the Java rewrite of the ziyuan77 web site.
 *
 * <p>The original project was a Flask + Flask-SocketIO + MongoDB application.
 * This port keeps the very same HTTP surface, templates and browser assets so
 * that the rendered pages and the JSON contracts stay byte compatible, while
 * the server side is implemented with Spring Boot.</p>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class WebJavaApplication {

    public static void main(String[] args) {
        SpringApplication.run(WebJavaApplication.class, args);
    }
}
