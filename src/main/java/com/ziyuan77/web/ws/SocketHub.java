package com.ziyuan77.web.ws;

import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Registry of the connected browser sessions together with a tiny
 * publish/subscribe layer (rooms + broadcast).
 *
 * <p>It replaces the Flask-SocketIO server: the browser side uses
 * {@code /static/js/socket-shim.js} which speaks the JSON protocol described in
 * that file, so all the page scripts can keep using
 * {@code socket.on()} / {@code socket.emit()} unchanged.</p>
 */
@Component
public class SocketHub {

    private static final Logger log = LoggerFactory.getLogger(SocketHub.class);

    private final ObjectMapper objectMapper;
    private final Map<String, Client> clients = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> rooms = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> userSessions = new ConcurrentHashMap<>();

    public SocketHub(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** Book-keeping for a single browser tab. */
    public static final class Client {
        private final String id;
        private final WebSocketSession session;
        private volatile String username;
        private volatile boolean admin;
        private final Set<String> rooms = ConcurrentHashMap.newKeySet();

        Client(String id, WebSocketSession session) {
            this.id = id;
            this.session = session;
        }

        public String getId() {
            return id;
        }

        public String getUsername() {
            return username;
        }

        public boolean isAdmin() {
            return admin;
        }

        public Set<String> getRooms() {
            return Collections.unmodifiableSet(rooms);
        }
    }

    public Client register(WebSocketSession session, String username, boolean admin) {
        Client client = new Client(session.getId(), session);
        client.username = username;
        client.admin = admin;
        clients.put(session.getId(), client);
        if (username != null) {
            userSessions.computeIfAbsent(username, key -> ConcurrentHashMap.newKeySet())
                    .add(session.getId());
        }
        return client;
    }

    public Client unregister(String sessionId) {
        Client client = clients.remove(sessionId);
        if (client != null) {
            client.rooms.forEach(room -> leaveRoom(sessionId, room));
            if (client.username != null) {
                Set<String> sessions = userSessions.get(client.username);
                if (sessions != null) {
                    sessions.remove(sessionId);
                    if (sessions.isEmpty()) {
                        userSessions.remove(client.username);
                    }
                }
            }
        }
        return client;
    }

    public Client get(String sessionId) {
        return clients.get(sessionId);
    }

    public Collection<Client> clients() {
        return clients.values();
    }

    public Set<String> sessionsOfUser(String username) {
        if (username == null) {
            return Set.of();
        }
        Set<String> sessions = userSessions.get(username);
        return sessions == null ? Set.of() : Set.copyOf(sessions);
    }

    public boolean isUserOnline(String username) {
        return !sessionsOfUser(username).isEmpty();
    }

    public int onlineUserCount() {
        return userSessions.size();
    }

    public void joinRoom(String sessionId, String room) {
        if (room == null) {
            return;
        }
        rooms.computeIfAbsent(room, key -> ConcurrentHashMap.newKeySet()).add(sessionId);
        Client client = clients.get(sessionId);
        if (client != null) {
            client.rooms.add(room);
        }
    }

    public void leaveRoom(String sessionId, String room) {
        Set<String> members = rooms.get(room);
        if (members != null) {
            members.remove(sessionId);
            if (members.isEmpty()) {
                rooms.remove(room);
            }
        }
        Client client = clients.get(sessionId);
        if (client != null) {
            client.rooms.remove(room);
        }
    }

    public Set<String> roomMembers(String room) {
        Set<String> members = rooms.get(room);
        return members == null ? Set.of() : Set.copyOf(new LinkedHashSet<>(members));
    }

    // ------------------------------------------------------------------
    // sending
    // ------------------------------------------------------------------

    public void send(String sessionId, String event, Object payload) {
        Client client = clients.get(sessionId);
        if (client != null) {
            write(client, envelope(event, payload));
        }
    }

    public void sendAck(String sessionId, Long ackId, Object payload) {
        Client client = clients.get(sessionId);
        if (client == null || ackId == null) {
            return;
        }
        Map<String, Object> message = new java.util.LinkedHashMap<>();
        message.put("a", ackId);
        message.put("d", payload);
        write(client, message);
    }

    public void broadcast(String event, Object payload) {
        Map<String, Object> message = envelope(event, payload);
        clients.values().forEach(client -> write(client, message));
    }

    public void toRoom(String room, String event, Object payload) {
        toRoom(room, event, payload, null);
    }

    public void toRoom(String room, String event, Object payload, String exceptSessionId) {
        Map<String, Object> message = envelope(event, payload);
        for (String sessionId : roomMembers(room)) {
            if (!sessionId.equals(exceptSessionId)) {
                Client client = clients.get(sessionId);
                if (client != null) {
                    write(client, message);
                }
            }
        }
    }

    public void toAdmins(String event, Object payload) {
        Map<String, Object> message = envelope(event, payload);
        clients.values().stream()
                .filter(Client::isAdmin)
                .forEach(client -> write(client, message));
    }

    public boolean hasAdmins() {
        return clients.values().stream().anyMatch(Client::isAdmin);
    }

    private Map<String, Object> envelope(String event, Object payload) {
        Map<String, Object> message = new java.util.LinkedHashMap<>();
        message.put("e", event);
        message.put("d", payload);
        return message;
    }

    private void write(Client client, Map<String, Object> message) {
        WebSocketSession session = client.session;
        if (!session.isOpen()) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(message);
            synchronized (session) {
                session.sendMessage(new TextMessage(json));
            }
        } catch (IOException | IllegalStateException ex) {
            log.debug("Unable to deliver message to {}: {}", client.id, ex.getMessage());
        }
    }
}
