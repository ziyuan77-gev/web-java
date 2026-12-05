package com.ziyuan77.web.controller;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.ziyuan77.web.config.AppProperties;
import com.ziyuan77.web.service.ChatService;
import com.ziyuan77.web.service.GeoLocationService;
import com.ziyuan77.web.service.NetworkQuotaService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * User accounts, administrator login and the small helper endpoints used by the
 * chat / network-test pages.
 */
@Controller
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final ChatService chatService;
    private final AppProperties properties;
    private final NetworkQuotaService quotaService;
    private final GeoLocationService geoLocationService;

    public AuthController(ChatService chatService, AppProperties properties,
                          NetworkQuotaService quotaService, GeoLocationService geoLocationService) {
        this.chatService = chatService;
        this.properties = properties;
        this.quotaService = quotaService;
        this.geoLocationService = geoLocationService;
    }

    // ------------------------------------------------------------------
    // chat users
    // ------------------------------------------------------------------

    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }

    @PostMapping("/register")
    @ResponseBody
    public ResponseEntity<Object> register(@RequestBody(required = false) Map<String, Object> body) {
        String username = body == null ? null : string(body.get("username"));
        String password = body == null ? null : string(body.get("password"));
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "用户名和密码不能为空"));
        }
        if (!chatService.register(username, password)) {
            return ResponseEntity.badRequest().body(Map.of("error", "用户名已存在"));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("message", "注册成功"));
    }

    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    @PostMapping("/login")
    @ResponseBody
    public ResponseEntity<Object> login(@RequestBody(required = false) Map<String, Object> body,
                                        HttpSession session) {
        String username = body == null ? null : string(body.get("username"));
        String password = body == null ? null : string(body.get("password"));
        if (username == null || password == null || !chatService.authenticate(username, password)) {
            return ResponseEntity.badRequest().body(Map.of("error", "用户名或密码错误"));
        }
        session.setAttribute("username", username);
        return ResponseEntity.ok(Map.of("message", "登录成功"));
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.removeAttribute("username");
        return "redirect:/login";
    }

    @GetMapping("/chat")
    public String chat(HttpSession session) {
        if (session.getAttribute("username") == null) {
            return "redirect:/login";
        }
        return "chat";
    }

    /** {@code POST /clean} - wipes the message board when the magic password is given. */
    @RequestMapping("/clean")
    @ResponseBody
    public ResponseEntity<Object> clean(@RequestBody(required = false) Map<String, Object> body) {
        String password = body == null ? null : string(body.get("password"));
        if (!properties.getCleanPassword().equals(password)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "密码错误"));
        }
        try {
            chatService.deleteAllMessages();
            return ResponseEntity.ok(Map.of("message", "所有消息已被清空"));
        } catch (Exception ex) {
            log.error("Error cleaning messages: {}", ex.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", String.valueOf(ex.getMessage())));
        }
    }

    // ------------------------------------------------------------------
    // administrator session
    // ------------------------------------------------------------------

    @GetMapping("/admin/login")
    public String adminLoginPage() {
        return "admin/login";
    }

    @PostMapping("/admin/login")
    public String adminLogin(@RequestParam(value = "password", required = false) String password,
                             HttpSession session) {
        if (password != null && password.equals(properties.getAdminPassword())) {
            session.setAttribute("is_admin", true);
            return "redirect:/admin/gomoku";
        }
        return "redirect:/admin/login?error=1";
    }

    @GetMapping("/admin/logout")
    public String adminLogout(HttpSession session) {
        session.removeAttribute("is_admin");
        return "redirect:/admin/login";
    }

    @GetMapping("/api/admin/check_auth")
    @ResponseBody
    public Map<String, Object> checkAuth(HttpSession session) {
        return Map.of("is_admin", Boolean.TRUE.equals(session.getAttribute("is_admin")));
    }

    /** {@code POST /api/admin/verify_ban_password}. */
    @PostMapping("/api/admin/verify_ban_password")
    @ResponseBody
    public Map<String, Object> verifyBanPassword(@RequestBody(required = false) Map<String, Object> body) {
        String password = body == null ? null : string(body.get("password"));
        return Map.of("success", properties.getBanPassword().equals(password));
    }

    /** {@code POST /api/admin_override} - unlocks the network tools. */
    @PostMapping("/api/admin_override")
    @ResponseBody
    public Map<String, Object> adminOverride(@RequestBody(required = false) Map<String, Object> body,
                                             HttpSession session,
                                             HttpServletRequest request) {
        String password = body == null ? null : string(body.get("password"));
        if (properties.getAdminPassword().equals(password)
                || properties.getBanPassword().equals(password)) {
            session.setAttribute("is_admin", true);
            return Map.of("success", true);
        }
        return Map.of("success", false);
    }

    /** {@code POST /api/logout}. */
    @PostMapping("/api/logout")
    @ResponseBody
    public Map<String, Object> apiLogout(HttpSession session) {
        session.removeAttribute("is_admin");
        session.removeAttribute("username");
        return Map.of("success", true);
    }

    /** {@code GET /api/test_limit} - remaining network tool invocations. */
    @GetMapping("/api/test_limit")
    @ResponseBody
    public Map<String, Object> testLimit(HttpSession session, HttpServletRequest request,
                                         @RequestParam(value = "consume", defaultValue = "false") boolean consume) {
        String ip = geoLocationService.visitorIp(request.getHeader("X-Forwarded-For"),
                request.getRemoteAddr());
        boolean admin = Boolean.TRUE.equals(session.getAttribute("is_admin"));
        if (consume) {
            quotaService.consume(ip, admin);
        }
        return quotaService.status(ip, admin);
    }

    private static String string(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
