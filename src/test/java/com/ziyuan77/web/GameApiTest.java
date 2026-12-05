package com.ziyuan77.web;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Game room endpoints: creation, joining, turn validation and the administrator
 * statistics API.  The in-memory rooms need no database.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class GameApiTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void gomokuRoomLifecycle() {
        assertThat(post("/create_game", Map.of("room", "room-a")))
                .containsEntry("player", 1)
                .containsEntry("room", "room-a");

        ResponseEntity<Map<String, Object>> duplicate = exchange(HttpMethod.POST, "/create_game",
                Map.of("room", "room-a"));
        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        assertThat(post("/join_game", Map.of("room", "room-a"))).containsEntry("player", 2);
        assertThat(exchange(HttpMethod.POST, "/join_game", Map.of("room", "room-a")).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        Map<String, Object> move = post("/make_move",
                Map.of("room", "room-a", "x", 7, "y", 7, "player", 1));
        assertThat(move).containsEntry("message", "移动成功").containsEntry("turn", 2);
        assertThat(move.get("last_move")).isEqualTo(Map.of("x", 7, "y", 7, "player", 1));

        assertThat(exchange(HttpMethod.POST, "/make_move",
                Map.of("room", "room-a", "x", 7, "y", 7, "player", 2)).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(exchange(HttpMethod.POST, "/make_move",
                Map.of("room", "room-a", "x", 8, "y", 8, "player", 1)).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        assertThat(exchange(HttpMethod.POST, "/reset_game", Map.of("room", "room-a")).getBody())
                .containsEntry("message", "游戏已重置");
        assertThat(exchange(HttpMethod.POST, "/delete_game", Map.of("room", "room-a")).getBody())
                .containsEntry("message", "房间删除成功");
        assertThat(exchange(HttpMethod.POST, "/delete_game", Map.of("room", "room-a")).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void gomokuWinIsDetected() {
        post("/create_game", Map.of("room", "win-room"));
        post("/join_game", Map.of("room", "win-room"));
        int[][] moves = {{0, 0}, {1, 0}, {0, 1}, {1, 1}, {0, 2}, {1, 2}, {0, 3}, {1, 3}, {0, 4}};
        Map<String, Object> last = null;
        for (int i = 0; i < moves.length; i++) {
            int player = i % 2 == 0 ? 1 : 2;
            last = post("/make_move", Map.of("room", "win-room", "x", moves[i][0],
                    "y", moves[i][1], "player", player));
        }
        assertThat(last).containsEntry("message", "玩家1获胜!").containsEntry("turn", 1);
        exchange(HttpMethod.POST, "/delete_game", Map.of("room", "win-room"));
    }

    @Test
    void otherGamesAcceptPlayers() {
        assertThat(post("/create_xiangqi_game", Map.of("room", "xq")).get("player")).isEqualTo("red");
        assertThat(post("/join_xiangqi_game", Map.of("room", "xq")).get("player")).isEqualTo("black");
        assertThat(post("/create_checkers_game", Map.of("room", "ch")).get("player")).isEqualTo("red");
        assertThat(post("/join_checkers_game", Map.of("room", "ch")).get("player")).isEqualTo("black");
        assertThat(post("/create_go_game", Map.of("room", "go-1", "vs_ai", true))
                .get("vs_ai")).isEqualTo(true);
        assertThat(post("/join_go_game", Map.of("room", "go-1")).get("player")).isEqualTo("white");
        assertThat(post("/close_xiangqi_game", Map.of("room", "xq"))).containsEntry("status", "success");
    }

    @Test
    void adminGomokuApiRequiresAuthentication() {
        assertThat(exchange(HttpMethod.GET, "/api/admin/gomoku/stats", null).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(exchange(HttpMethod.GET, "/api/admin/system/stats", null).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void networkDiagnosticsWork() {
        Map<String, Object> tcping = get("/api/tcping?target=127.0.0.1&port=80");
        assertThat(tcping).containsKey("success");
        Map<String, Object> ports = get("/api/ports?target=127.0.0.1&ports=9999");
        assertThat(ports).containsEntry("success", true);
    }

    @Test
    void passwordGeneratorValidatesItsInput() {
        assertThat(post("/password", Map.of("length", 16, "num", "true", "letter", "true",
                "symbol", "false")).get("password")).isInstanceOf(String.class);
        assertThat(exchange(HttpMethod.POST, "/password", Map.of("length", 16)).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(exchange(HttpMethod.POST, "/password", Map.of("length", 3, "num", "true",
                "requiredChars", "abcd")).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private Map<String, Object> post(String path, Map<String, Object> body) {
        ResponseEntity<Map<String, Object>> response = exchange(HttpMethod.POST, path, body);
        assertThat(response.getStatusCode().is2xxSuccessful())
                .as("POST %s -> %s", path, response.getBody()).isTrue();
        return response.getBody();
    }

    private Map<String, Object> get(String path) {
        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(path, HttpMethod.GET,
                null, new ParameterizedTypeReference<>() {
                });
        return response.getBody();
    }

    private ResponseEntity<Map<String, Object>> exchange(HttpMethod method, String path,
                                                         Map<String, Object> body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.exchange(path, method, new HttpEntity<>(body, headers),
                new ParameterizedTypeReference<>() {
                });
    }
}
