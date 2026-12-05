package com.ziyuan77.web;

import java.net.URI;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the WebSocket protocol replacing Flask-SocketIO: room joining, the
 * {@code update_board} broadcasts of the board games and chat messages.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebSocketGameTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void xiangqiMovesAreBroadcastToTheRoom() throws Exception {
        restTemplate.postForEntity("/create_xiangqi_game", Map.of("room", "ws-xq"), String.class);
        restTemplate.postForEntity("/join_xiangqi_game", Map.of("room", "ws-xq"), String.class);

        try (Client red = Client.connect(port)) {
            red.send("join", Map.of("room", "ws-xq"));
            red.await("message", 5);

            red.send("make_move", Map.of("room", "ws-xq", "piece", "red_pao1",
                    "fromX", 2, "fromY", 1, "toX", 2, "toY", 4));

            Map<String, Object> update = red.await("update_board", 5);
            assertThat(update).containsEntry("piece", "red_pao1")
                    .containsEntry("toX", 2)
                    .containsEntry("toY", 4)
                    .containsEntry("turn", "black");
        }
    }

    @Test
    void goMovesUpdateTheBoardAndAnswerTheAck() throws Exception {
        restTemplate.postForEntity("/create_go_game", Map.of("room", "ws-go"), String.class);

        try (Client black = Client.connect(port)) {
            black.send("join", Map.of("room", "ws-go"));
            black.await("message", 5);

            black.sendWithAck("make_go_move", Map.of("room", "ws-go", "x", 3, "y", 3,
                    "color", "black"));

            Map<String, Object> update = black.await("update_go_board", 5);
            Map<String, Object> ack = black.awaitAck(5);
            assertThat(ack).containsEntry("success", true);
            assertThat(update).containsEntry("turn", "white");
            assertThat(String.valueOf(update.get("board"))).contains("[0, 0, 0, 1, 0");
        }
    }

    @Test
    void chatMessagesAreEchoedToTheRoom() throws Exception {
        try (Client client = Client.connect(port)) {
            client.send("join", Map.of("room", "chat-room"));
            client.await("message", 5);

            client.send("chat_message", Map.of("room", "chat-room", "message", "你好",
                    "player", 1));
            Map<String, Object> message = client.await("chat_message", 5);
            assertThat(message).containsEntry("message", "你好").containsKey("timestamp");
        }
    }

    /** Tiny test client speaking the JSON protocol of socket-shim.js. */
    private static final class Client extends TextWebSocketHandler implements AutoCloseable {

        private final BlockingQueue<Map<String, Object>> frames = new LinkedBlockingQueue<>();
        private WebSocketSession session;

        static Client connect(int port) throws Exception {
            StandardWebSocketClient client = new StandardWebSocketClient();
            Client handler = new Client();
            handler.session = client.execute(handler,
                    "ws://localhost:" + port + "/ws").get(5, TimeUnit.SECONDS);
            assertThat(handler.session.isOpen()).isTrue();
            return handler;
        }

        @Override
        protected void handleTextMessage(WebSocketSession session, TextMessage message) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> frame = MAPPER.readValue(message.getPayload(), Map.class);
                frames.add(frame);
            } catch (Exception ignored) {
                // ignore malformed frames
            }
        }

        void send(String event, Map<String, Object> data) throws Exception {
            session.sendMessage(new TextMessage(MAPPER.writeValueAsString(Map.of("e", event, "d", data))));
        }

        void sendWithAck(String event, Map<String, Object> data) throws Exception {
            Map<String, Object> frame = new java.util.LinkedHashMap<>();
            frame.put("e", event);
            frame.put("d", data);
            frame.put("a", 1);
            session.sendMessage(new TextMessage(MAPPER.writeValueAsString(frame)));
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> await(String event, int seconds) throws InterruptedException {
            long deadline = System.currentTimeMillis() + seconds * 1000L;
            while (System.currentTimeMillis() < deadline) {
                Map<String, Object> frame = frames.poll(deadline - System.currentTimeMillis(),
                        TimeUnit.MILLISECONDS);
                if (frame == null) {
                    break;
                }
                if (event.equals(frame.get("e"))) {
                    return (Map<String, Object>) frame.get("d");
                }
            }
            throw new AssertionError("No '" + event + "' frame received");
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> awaitAck(int seconds) throws InterruptedException {
            long deadline = System.currentTimeMillis() + seconds * 1000L;
            while (System.currentTimeMillis() < deadline) {
                Map<String, Object> frame = frames.poll(deadline - System.currentTimeMillis(),
                        TimeUnit.MILLISECONDS);
                if (frame == null) {
                    break;
                }
                if (frame.get("a") != null) {
                    return (Map<String, Object>) frame.get("d");
                }
            }
            throw new AssertionError("No acknowledgement received");
        }

        @Override
        public void close() throws Exception {
            if (session != null && session.isOpen()) {
                session.close();
            }
        }
    }
}
