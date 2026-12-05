package com.ziyuan77.web.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;

/**
 * JSON error responses, mirroring the {@code errorhandler(404)} /
 * {@code errorhandler(500)} handlers of the Flask application.
 */
@Controller
public class JsonErrorController implements ErrorController {

    private static final Logger log = LoggerFactory.getLogger(JsonErrorController.class);

    @RequestMapping("/error")
    public ResponseEntity<Map<String, Object>> handle(HttpServletRequest request) {
        Object status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int code = status == null ? 500 : Integer.parseInt(String.valueOf(status));
        String message = switch (code) {
            case 404 -> "Page not found";
            case 403 -> "Forbidden";
            case 405 -> "Method not allowed";
            default -> "Internal server error";
        };
        if (code == 404) {
            log.error("Page not found: {}", request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI));
        } else if (code >= 500) {
            Object exception = request.getAttribute(RequestDispatcher.ERROR_EXCEPTION);
            log.error("Internal server error: {}", exception == null ? message : exception);
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("error", message);
        return ResponseEntity.status(code).body(payload);
    }
}
