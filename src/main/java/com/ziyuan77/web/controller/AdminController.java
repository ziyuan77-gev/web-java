package com.ziyuan77.web.controller;

import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;

import com.ziyuan77.web.config.AdminRequired;
import com.ziyuan77.web.service.ChatService;
import com.ziyuan77.web.service.FeedbackService;
import com.ziyuan77.web.service.LogService;
import com.ziyuan77.web.service.StatsBroadcaster;
import com.ziyuan77.web.service.SystemMonitorService;

/**
 * Administrator pages and their JSON APIs.
 */
@Controller
public class AdminController {

    private final SystemMonitorService systemMonitor;
    private final StatsBroadcaster statsBroadcaster;
    private final LogService logService;
    private final FeedbackService feedbackService;
    private final ChatService chatService;

    public AdminController(SystemMonitorService systemMonitor, StatsBroadcaster statsBroadcaster,
                           LogService logService, FeedbackService feedbackService,
                           ChatService chatService) {
        this.systemMonitor = systemMonitor;
        this.statsBroadcaster = statsBroadcaster;
        this.logService = logService;
        this.feedbackService = feedbackService;
        this.chatService = chatService;
    }

    // ------------------------------------------------------------------
    // pages
    // ------------------------------------------------------------------

    @AdminRequired
    @GetMapping("/admin")
    public String adminIndex() {
        return "admin/index";
    }

    @AdminRequired
    @GetMapping("/admin/system")
    public String adminSystem() {
        return "admin/system";
    }

    @AdminRequired
    @GetMapping("/admin/logs")
    public String adminLogs() {
        return "admin/logs";
    }

    @AdminRequired
    @GetMapping("/admin/feedback")
    public String adminFeedback() {
        return "admin/feedback";
    }

    @AdminRequired
    @GetMapping("/admin/daily")
    public String adminDaily() {
        return "admin/daily";
    }

    @AdminRequired
    @GetMapping("/admin/users")
    public String adminUsers() {
        return "admin/users";
    }

    // ------------------------------------------------------------------
    // APIs
    // ------------------------------------------------------------------

    /** {@code GET /api/admin/system/stats}. */
    @AdminRequired
    @GetMapping("/api/admin/system/stats")
    @ResponseBody
    public Map<String, Object> systemStats() {
        return systemMonitor.snapshot();
    }

    /** {@code POST /api/admin/logs}. */
    @AdminRequired
    @PostMapping("/api/admin/logs")
    @ResponseBody
    public Map<String, Object> logs(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> data = body == null ? Map.of() : body;
        return logService.query(string(data.get("level"), "all"),
                string(data.get("search"), ""),
                string(data.get("startDate"), null),
                string(data.get("endDate"), null),
                integer(data.get("page"), 1),
                integer(data.get("pageSize"), 50));
    }

    /** {@code GET /api/admin/feedback}. */
    @AdminRequired
    @GetMapping("/api/admin/feedback")
    @ResponseBody
    public Map<String, Object> feedback() {
        return feedbackService.list();
    }

    /** {@code GET /api/admin/users} - chat accounts and their friend lists. */
    @AdminRequired
    @GetMapping("/api/admin/users")
    @ResponseBody
    public Map<String, Object> users() {
        return Map.of("success", true, "users", chatService.userSummaries());
    }

    /** Hook used by the admin UI after changing the refresh interval. */
    @AdminRequired
    @PostMapping("/api/admin/system/refresh")
    @ResponseBody
    public Map<String, Object> refresh() {
        statsBroadcaster.pushNow();
        return Map.of("success", true);
    }

    private static String string(Object value, String fallback) {
        return value == null ? fallback : String.valueOf(value);
    }

    private static int integer(Object value, int fallback) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }
}
