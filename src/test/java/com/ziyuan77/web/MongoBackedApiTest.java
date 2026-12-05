package com.ziyuan77.web;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestTemplate;

import de.bwaldvogel.mongo.MongoServer;
import de.bwaldvogel.mongo.backend.memory.MemoryBackend;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Exercises the MongoDB backed features (accounts, chat users, daily entries,
 * feedback, admin login) against an in-memory Mongo server.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MongoBackedApiTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final MongoServer MONGO_SERVER;
    private static final String MONGO_URI;

    static {
        MONGO_SERVER = new MongoServer(new MemoryBackend());
        java.net.InetSocketAddress address = MONGO_SERVER.bind();
        MONGO_URI = "mongodb://" + address.getHostString() + ":" + address.getPort() + "/chat";
    }

    @DynamicPropertySource
    static void mongoProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", () -> MONGO_URI);
        registry.add("app.geo-lookup-enabled", () -> "false");
    }

    @AfterAll
    static void stopMongo() {
        MONGO_SERVER.shutdownNow();
    }

    @LocalServerPort
    private int port;

    @Test
    @SuppressWarnings("unchecked")
    void registerLoginAndFriendFlow() {
        SessionClient alice = client();
        assertThat(alice.post("/register", Map.of("username", "alice", "password", "secret123"))
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(alice.post("/register", Map.of("username", "bob", "password", "secret123"))
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(alice.post("/register", Map.of("username", "alice", "password", "secret123"))
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        assertThat(alice.post("/login", Map.of("username", "alice", "password", "wrong"))
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(alice.post("/login", Map.of("username", "alice", "password", "secret123"))
                .getStatusCode()).isEqualTo(HttpStatus.OK);

        assertThat(client().get("/get_friends").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        assertThat(alice.postJson("/add_friend", Map.of("friend_username", "bob")))
                .containsEntry("message", "好友添加成功");

        Map<String, Object> friends = alice.getJson("/get_friends");
        assertThat((List<Object>) friends.get("friends")).contains("bob");

        assertThat(alice.postJson("/remove_friend", Map.of("friend_username", "bob")))
                .containsEntry("message", "好友已删除");
    }

    @Test
    void dailyEntriesCrud() {
        SessionClient admin = adminClient();
        Map<String, Object> created = admin.postJson("/api/admin/daily/entries",
                Map.of("date", "2025/01/11", "content", "第一条记录"));
        assertThat(created).containsEntry("success", true);
        String id = String.valueOf(created.get("id"));

        Map<String, Object> list = anonymous().getJson("/api/admin/daily/entries");
        assertThat(list).containsEntry("success", true);
        assertThat(String.valueOf(list.get("entries"))).contains("第一条记录").contains("$oid");

        assertThat(admin.putJson("/api/admin/daily/entries",
                Map.of("id", id, "date", "2025/01/11", "content", "更新后的记录")))
                .containsEntry("success", true);

        assertThat(admin.deleteJson("/api/admin/daily/entries?id=" + id))
                .containsEntry("success", true);
    }

    @Test
    void anonymousCannotMutateDailyEntries() {
        assertThat(anonymous().post("/api/admin/daily/entries",
                Map.of("date", "2025/01/11", "content", "nope")).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void feedbackIsStoredAndListedForAdmins() {
        assertThat(anonymous().postJson("/api/feedback", Map.of("type", "建议", "content", "很好用")))
                .containsEntry("success", true);

        Map<String, Object> response = adminClient().getJson("/api/admin/feedback");
        assertThat(response).containsEntry("success", true);
        assertThat(String.valueOf(response.get("feedback"))).contains("很好用");
    }

    @Test
    void adminLoginProtectsTheDashboard() {
        ResponseEntity<String> anonymousPage = anonymous().get("/admin/system");
        assertThat(anonymousPage.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(anonymousPage.getBody()).contains("ziyuan77的网站");

        SessionClient admin = adminClient();
        assertThat(admin.get("/admin/system").getBody()).contains("系统监控");
        assertThat(admin.get("/admin/daily").getBody()).contains("日常");
        assertThat(admin.get("/admin/users").getBody()).contains("用户管理");
        assertThat(admin.get("/admin/gomoku").getBody()).contains("五子棋");
        assertThat(admin.get("/admin/logs").getBody()).contains("日志");
        assertThat(admin.getJson("/api/admin/gomoku/stats")).containsKey("activeRooms");
        assertThat(admin.getJson("/api/admin/users")).containsKey("users");
    }

    @Test
    void messageBoardIsReadable() {
        assertThat(anonymous().getJson("/get_messages")).containsKey("messages");
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private SessionClient anonymous() {
        return client();
    }

    private SessionClient client() {
        return new SessionClient("http://localhost:" + port);
    }

    private SessionClient adminClient() {
        SessionClient client = client();
        ResponseEntity<String> response = client.postForm("/admin/login", "password=admin123");
        assertThat(response.getStatusCode().is3xxRedirection()).isTrue();
        assertThat(client.cookie()).isNotNull();
        return client;
    }

    /** Minimal HTTP client that keeps the signed session cookie across requests. */
    private static final class SessionClient {

        private final TestRestTemplate template = new TestRestTemplate();
        private final String baseUrl;
        private String cookie;

        private SessionClient(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        String cookie() {
            return cookie;
        }

        ResponseEntity<String> get(String path) {
            return exchange(HttpMethod.GET, path, null, MediaType.APPLICATION_JSON);
        }

        Map<String, Object> getJson(String path) {
            return parse(get(path).getBody());
        }

        ResponseEntity<String> post(String path, Map<String, Object> body) {
            return exchange(HttpMethod.POST, path, body, MediaType.APPLICATION_JSON);
        }

        Map<String, Object> postJson(String path, Map<String, Object> body) {
            return parse(post(path, body).getBody());
        }

        Map<String, Object> putJson(String path, Map<String, Object> body) {
            return parse(exchange(HttpMethod.PUT, path, body, MediaType.APPLICATION_JSON).getBody());
        }

        Map<String, Object> deleteJson(String path) {
            return parse(exchange(HttpMethod.DELETE, path, null, MediaType.APPLICATION_JSON).getBody());
        }

        ResponseEntity<String> postForm(String path, String form) {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            if (cookie != null) {
                headers.add(HttpHeaders.COOKIE, cookie);
            }
            ResponseEntity<String> response = template.exchange(baseUrl + path, HttpMethod.POST,
                    new HttpEntity<>(form, headers), String.class);
            storeCookie(response);
            return response;
        }

        private ResponseEntity<String> exchange(HttpMethod method, String path, Object body,
                                                MediaType type) {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(type);
            if (cookie != null) {
                headers.add(HttpHeaders.COOKIE, cookie);
            }
            ResponseEntity<String> response = template.exchange(baseUrl + path, method,
                    new HttpEntity<>(body, headers), String.class);
            storeCookie(response);
            return response;
        }

        private void storeCookie(ResponseEntity<String> response) {
            List<String> cookies = response.getHeaders().get(HttpHeaders.SET_COOKIE);
            if (cookies != null && !cookies.isEmpty()) {
                cookie = cookies.get(0).split(";")[0];
            }
        }

        @SuppressWarnings("unchecked")
        private Map<String, Object> parse(String json) {
            if (json == null || json.isBlank()) {
                return Map.of();
            }
            try {
                return MAPPER.readValue(json, Map.class);
            } catch (Exception ex) {
                return Map.of();
            }
        }
    }
}
