package com.ziyuan77.web.controller;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.ziyuan77.web.service.ChatService;
import com.ziyuan77.web.util.MongoJson;

import jakarta.servlet.http.HttpSession;

/**
 * Message board and friend list endpoints.
 */
@RestController
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    /** {@code GET /get_messages}. */
    @GetMapping("/get_messages")
    public Map<String, Object> messages() {
        try {
            List<Map<String, Object>> messages = new ArrayList<>();
            for (Document document : chatService.messages()) {
                messages.add(MongoJson.extended(document));
            }
            return Map.of("messages", messages);
        } catch (Exception ex) {
            log.error("Error retrieving messages from MongoDB: {}", ex.getMessage());
            return Map.of("error", String.valueOf(ex.getMessage()));
        }
    }

    /** {@code POST /add_friend}. */
    @PostMapping("/add_friend")
    public ResponseEntity<Object> addFriend(@RequestBody(required = false) Map<String, Object> body,
                                            HttpSession session) {
        String username = string(session.getAttribute("username"));
        if (username == null) {
            return ResponseEntity.status(401).body(Map.of("error", "用户未登录"));
        }
        String friend = body == null ? null : string(body.get("friend_username"));
        if (friend == null || friend.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "好友用户名不能为空"));
        }
        if (friend.equals(username)) {
            return ResponseEntity.badRequest().body(Map.of("error", "不能添加自己为好友"));
        }
        if (!chatService.userExists(friend)) {
            return ResponseEntity.status(404).body(Map.of("error", "好友用户不存在"));
        }
        if (chatService.friends(username).contains(friend)) {
            return ResponseEntity.badRequest().body(Map.of("error", "该用户已经是您的好友"));
        }
        chatService.addFriend(username, friend);
        return ResponseEntity.ok(Map.of("message", "好友添加成功"));
    }

    /** {@code GET /get_friends}. */
    @GetMapping("/get_friends")
    public ResponseEntity<Object> friends(HttpSession session) {
        String username = string(session.getAttribute("username"));
        if (username == null) {
            return ResponseEntity.status(401).body(Map.of("error", "用户未登录"));
        }
        if (!chatService.userExists(username)) {
            return ResponseEntity.status(404).body(Map.of("error", "用户不存在"));
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("friends", chatService.friends(username));
        return ResponseEntity.ok(payload);
    }

    /** {@code POST /remove_friend}. */
    @PostMapping("/remove_friend")
    public ResponseEntity<Object> removeFriend(@RequestBody(required = false) Map<String, Object> body,
                                               HttpSession session) {
        String username = string(session.getAttribute("username"));
        if (username == null) {
            return ResponseEntity.status(401).body(Map.of("error", "用户未登录"));
        }
        String friend = body == null ? null : string(body.get("friend_username"));
        if (friend == null || friend.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "好友用户名不能为空"));
        }
        chatService.removeFriend(username, friend);
        return ResponseEntity.ok(Map.of("message", "好友已删除"));
    }

    private static String string(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
