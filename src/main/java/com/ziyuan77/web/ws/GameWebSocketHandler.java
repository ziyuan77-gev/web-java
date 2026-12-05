package com.ziyuan77.web.ws;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ziyuan77.web.service.ChatService;
import com.ziyuan77.web.service.CheckersService;
import com.ziyuan77.web.service.GoService;
import com.ziyuan77.web.service.XiangqiService;
import com.ziyuan77.web.util.DateTimes;

/**
 * Receives the browser events previously handled by
 * {@code @socketio.on(...)} in {@code app/routes.py} and dispatches them to the
 * game / chat services.
 */
@Component
public class GameWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(GameWebSocketHandler.class);

    private final SocketHub hub;
    private final ObjectMapper objectMapper;
    private final ChatService chatService;
    private final XiangqiService xiangqiService;
    private final CheckersService checkersService;
    private final GoService goService;

    /** Interval (ms) of the {@code system_stats_update} pushes; adjustable by admins. */
    private volatile long statsInterval = 5000;

    public GameWebSocketHandler(SocketHub hub, ObjectMapper objectMapper, ChatService chatService,
                                XiangqiService xiangqiService, CheckersService checkersService,
                                GoService goService) {
        this.hub = hub;
        this.objectMapper = objectMapper;
        this.chatService = chatService;
        this.xiangqiService = xiangqiService;
        this.checkersService = checkersService;
        this.goService = goService;
    }

    public long getStatsInterval() {
        return statsInterval;
    }

    // ------------------------------------------------------------------
    // lifecycle
    // ------------------------------------------------------------------

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String username = attribute(session, "username");
        boolean admin = Boolean.TRUE.equals(session.getAttributes().get("is_admin"));
        hub.register(session, username, admin);
        if (username != null) {
            hub.broadcast("update_online_count", Map.of("count", hub.onlineUserCount()));
        }
        log.debug("WebSocket connected: {} (user={}, admin={})", session.getId(), username, admin);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        SocketHub.Client client = hub.unregister(session.getId());
        if (client != null) {
            for (String room : client.getRooms()) {
                hub.toRoom(room, "player_disconnected",
                        Map.of("message", "对手已断开连接"));
            }
            if (client.getUsername() != null) {
                hub.broadcast("update_online_count", Map.of("count", hub.onlineUserCount()));
            }
        }
        log.debug("WebSocket closed: {} ({})", session.getId(), status);
    }

    private String attribute(WebSocketSession session, String name) {
        Object value = session.getAttributes().get(name);
        return value == null ? null : String.valueOf(value);
    }

    // ------------------------------------------------------------------
    // dispatch
    // ------------------------------------------------------------------

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        SocketMessage incoming;
        try {
            incoming = objectMapper.readValue(message.getPayload(), SocketMessage.class);
        } catch (Exception ex) {
            log.debug("Ignoring malformed WebSocket frame: {}", message.getPayload());
            return;
        }
        String event = incoming.getE();
        if (event == null) {
            return;
        }
        try {
            Object ack = dispatch(session, event, incoming);
            if (incoming.getA() != null) {
                hub.sendAck(session.getId(), incoming.getA(), ack == null ? Map.of() : ack);
            }
        } catch (Exception ex) {
            log.error("Error handling WebSocket event '{}': {}", event, ex.getMessage(), ex);
            if (incoming.getA() != null) {
                hub.sendAck(session.getId(), incoming.getA(),
                        Map.of("success", false, "error", String.valueOf(ex.getMessage())));
            }
        }
    }

    private Object dispatch(WebSocketSession session, String event, SocketMessage message) {
        String sessionId = session.getId();
        String room = message.string("room");
        switch (event) {
            case "join" -> {
                hub.joinRoom(sessionId, room);
                hub.toRoom(room, "message", Map.of("msg", "A player has entered the room."));
                return Map.of("success", true);
            }
            case "leave" -> {
                hub.toRoom(room, "message",
                        Map.of("msg", message.string("username") + " has left the room."));
                hub.leaveRoom(sessionId, room);
                return Map.of("success", true);
            }
            case "message" -> {
                Map<String, Object> saved = chatService.saveMessage(new LinkedHashMap<>(message.dataAsMap()));
                hub.broadcast("message", saved);
                return Map.of("success", true);
            }
            case "private_message" -> {
                return handlePrivateMessage(sessionId, message);
            }
            case "chat_message" -> {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("message", message.string("message"));
                payload.put("player", message.integer("player"));
                payload.put("timestamp", DateTimes.time());
                hub.toRoom(room, "chat_message", payload);
                return Map.of("success", true);
            }
            case "make_move" -> {
                xiangqiService.applyMove(room, message.string("piece"), message.integer("fromX"),
                        message.integer("fromY"), message.integer("toX"), message.integer("toY"),
                        message.string("capturedPiece"));
                return Map.of("success", true);
            }
            case "make_checkers_move" -> {
                checkersService.applyMove(room, message.string("piece"), message.integer("fromX"),
                        message.integer("fromY"), message.integer("toX"), message.integer("toY"),
                        message.stringList("capturedPieces"));
                return Map.of("success", true);
            }
            case "make_go_move" -> {
                return goService.applyMove(room, message.integer("x"), message.integer("y"),
                        message.string("color"));
            }
            case "go_pass" -> {
                goService.pass(room);
                return Map.of("success", true);
            }
            case "go_resign" -> {
                goService.resign(room, resolveResignColor(room));
                return Map.of("success", true);
            }
            case "go_count" -> {
                goService.count(room);
                return Map.of("success", true);
            }
            case "player_left" -> {
                xiangqiService.playerLeft(room, sessionId);
                return Map.of("success", true);
            }
            case "update_interval" -> {
                Integer interval = message.integer("interval");
                if (interval != null && interval >= 1000) {
                    statsInterval = interval;
                }
                return Map.of("success", true);
            }
            case "disconnect" -> {
                SocketHub.Client client = hub.get(sessionId);
                if (client != null) {
                    for (String joined : client.getRooms()) {
                        hub.toRoom(joined, "player_disconnected", Map.of("message", "对手已断开连接"));
                        hub.leaveRoom(sessionId, joined);
                    }
                }
                return Map.of("success", true);
            }
            default -> {
                log.debug("Unhandled WebSocket event '{}'", event);
                return Map.of("success", false, "error", "unknown event");
            }
        }
    }

    private Object handlePrivateMessage(String sessionId, SocketMessage message) {
        Map<String, Object> data = new LinkedHashMap<>(message.dataAsMap());
        String sender = message.string("sender");
        String recipient = message.string("recipient");
        if (sender == null || recipient == null) {
            return Map.of("success", false, "error", "缺少发送者或接收者");
        }
        if (!chatService.userExists(sender)) {
            return Map.of("success", false, "error", "发送者不存在");
        }
        if (!chatService.areFriends(sender, recipient)) {
            return Map.of("success", false, "error", "接收者不是您的好友");
        }
        Map<String, Object> saved = chatService.savePrivateMessage(data);
        Set<String> recipientSessions = hub.sessionsOfUser(recipient);
        if (!recipientSessions.isEmpty()) {
            recipientSessions.forEach(id -> hub.send(id, "private_message", saved));
            hub.send(sessionId, "private_message", saved);
            return Map.of("success", true);
        }
        chatService.markUnread(String.valueOf(saved.get("_id")));
        return Map.of("success", true, "message", "用户不在线，消息已存储");
    }

    /**
     * The browser only sends {@code {room}} when resigning, so the colour is
     * derived from the room: against the built-in engine the human gives up,
     * otherwise the player whose turn it is.
     */
    private String resolveResignColor(String roomId) {
        var room = goService.room(roomId);
        if (room == null) {
            return "black";
        }
        if (room.isVsAi() && room.getAiColor() != null) {
            return "black".equals(room.getAiColor()) ? "white" : "black";
        }
        return room.getTurn();
    }
}
