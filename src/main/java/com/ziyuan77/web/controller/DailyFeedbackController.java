package com.ziyuan77.web.controller;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ziyuan77.web.service.DailyService;
import com.ziyuan77.web.service.FeedbackService;

import jakarta.servlet.http.HttpSession;

/**
 * Daily entries and feedback submission.
 */
@RestController
public class DailyFeedbackController {

    private static final Logger log = LoggerFactory.getLogger(DailyFeedbackController.class);

    private final DailyService dailyService;
    private final FeedbackService feedbackService;

    public DailyFeedbackController(DailyService dailyService, FeedbackService feedbackService) {
        this.dailyService = dailyService;
        this.feedbackService = feedbackService;
    }

    // --------------------------- daily ---------------------------

    /**
     * {@code /api/admin/daily/entries} - GET is public, the mutating verbs require
     * administrator rights (checked here instead of through the interceptor so the
     * public GET keeps working).
     */
    @GetMapping("/api/admin/daily/entries")
    public Map<String, Object> entries() {
        return dailyService.entries();
    }

    @PostMapping("/api/admin/daily/entries")
    public ResponseEntity<Object> create(@RequestBody(required = false) Map<String, Object> body,
                                         HttpSession session) {
        ResponseEntity<Object> denied = requireAdmin(session);
        if (denied != null) {
            return denied;
        }
        return ResponseEntity.ok(dailyService.create(body));
    }

    @PutMapping("/api/admin/daily/entries")
    public ResponseEntity<Object> update(@RequestBody(required = false) Map<String, Object> body,
                                         HttpSession session) {
        ResponseEntity<Object> denied = requireAdmin(session);
        if (denied != null) {
            return denied;
        }
        return ResponseEntity.ok(dailyService.update(body));
    }

    @PutMapping("/api/admin/daily/entries/{id}")
    public ResponseEntity<Object> updateById(@PathVariable String id,
                                             @RequestBody(required = false) Map<String, Object> body,
                                             HttpSession session) {
        ResponseEntity<Object> denied = requireAdmin(session);
        if (denied != null) {
            return denied;
        }
        Map<String, Object> data = body == null ? new java.util.LinkedHashMap<>()
                : new java.util.LinkedHashMap<>(body);
        data.put("id", id);
        return ResponseEntity.ok(dailyService.update(data));
    }

    @DeleteMapping("/api/admin/daily/entries")
    public ResponseEntity<Object> delete(@RequestParam(value = "id", required = false) String id,
                                         HttpSession session) {
        ResponseEntity<Object> denied = requireAdmin(session);
        if (denied != null) {
            return denied;
        }
        return ResponseEntity.ok(dailyService.delete(id));
    }

    @DeleteMapping("/api/admin/daily/entries/{id}")
    public ResponseEntity<Object> deleteById(@PathVariable String id, HttpSession session) {
        ResponseEntity<Object> denied = requireAdmin(session);
        if (denied != null) {
            return denied;
        }
        return ResponseEntity.ok(dailyService.delete(id));
    }

    // -------------------------- feedback --------------------------

    /** {@code POST /api/feedback}. */
    @PostMapping("/api/feedback")
    public Map<String, Object> submitFeedback(@RequestBody(required = false) Map<String, Object> body) {
        return feedbackService.submit(body);
    }

    private ResponseEntity<Object> requireAdmin(HttpSession session) {
        if (Boolean.TRUE.equals(session.getAttribute("is_admin"))) {
            return null;
        }
        log.debug("Rejected daily mutation: administrator rights required");
        return ResponseEntity.status(403)
                .body(Map.of("success", false, "error", "需要管理员权限"));
    }
}
