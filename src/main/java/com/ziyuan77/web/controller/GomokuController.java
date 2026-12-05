package com.ziyuan77.web.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;

import com.ziyuan77.web.config.AdminRequired;
import com.ziyuan77.web.service.GomokuService;
import com.ziyuan77.web.util.Responses;

/**
 * Gomoku rooms: the {@code /gomoku} page endpoints and the administrator views.
 */
@Controller
public class GomokuController {

    private final GomokuService gomokuService;

    public GomokuController(GomokuService gomokuService) {
        this.gomokuService = gomokuService;
    }

    @PostMapping("/create_game")
    @ResponseBody
    public ResponseEntity<Object> createGame(@RequestBody(required = false) Map<String, Object> body) {
        String room = body == null ? null : string(body.get("room"));
        boolean allowUndo = body != null && Boolean.parseBoolean(String.valueOf(body.get("allow_undo")));
        boolean allowSurrender = body == null || body.get("allow_surrender") == null
                || Boolean.parseBoolean(String.valueOf(body.get("allow_surrender")));
        return Responses.of(gomokuService.createRoom(room, allowUndo, allowSurrender));
    }

    @PostMapping("/join_game")
    @ResponseBody
    public ResponseEntity<Object> joinGame(@RequestBody(required = false) Map<String, Object> body) {
        return Responses.of(gomokuService.joinRoom(body == null ? null : string(body.get("room"))));
    }

    @PostMapping("/create_gomoku_game")
    @ResponseBody
    public ResponseEntity<Object> createGomokuGame(@RequestBody(required = false) Map<String, Object> body) {
        return Responses.of(gomokuService.createGomokuGame(body == null ? null : string(body.get("room"))));
    }

    @PostMapping("/join_gomoku_game")
    @ResponseBody
    public ResponseEntity<Object> joinGomokuGame(@RequestBody(required = false) Map<String, Object> body) {
        return Responses.of(gomokuService.joinGomokuGame(body == null ? null : string(body.get("room"))));
    }

    @PostMapping("/make_move")
    @ResponseBody
    public ResponseEntity<Object> makeMove(@RequestBody(required = false) Map<String, Object> body) {
        if (body == null) {
            return Responses.of(com.ziyuan77.web.model.ApiResult.error(400, "请求数据不完整"));
        }
        return Responses.of(gomokuService.makeMove(string(body.get("room")),
                toInteger(body.get("x")), toInteger(body.get("y")), toInteger(body.get("player"))));
    }

    @PostMapping("/reset_game")
    @ResponseBody
    public ResponseEntity<Object> resetGame(@RequestBody(required = false) Map<String, Object> body) {
        return Responses.of(gomokuService.reset(body == null ? null : string(body.get("room"))));
    }

    @PostMapping("/close_room")
    @ResponseBody
    public ResponseEntity<Object> closeRoom(@RequestBody(required = false) Map<String, Object> body) {
        return Responses.of(gomokuService.close(body == null ? null : string(body.get("room"))));
    }

    @PostMapping("/delete_game")
    @ResponseBody
    public ResponseEntity<Object> deleteGame(@RequestBody(required = false) Map<String, Object> body) {
        return Responses.of(gomokuService.delete(body == null ? null : string(body.get("room"))));
    }

    @PostMapping("/undo_move")
    @ResponseBody
    public ResponseEntity<Object> undoMove(@RequestBody(required = false) Map<String, Object> body) {
        return Responses.of(gomokuService.undo(body == null ? null : string(body.get("room"))));
    }

    @PostMapping("/surrender")
    @ResponseBody
    public ResponseEntity<Object> surrender(@RequestBody(required = false) Map<String, Object> body) {
        String room = body == null ? null : string(body.get("room"));
        Integer player = body == null ? 1 : toInteger(body.get("player"));
        return Responses.of(gomokuService.surrender(room, player == null ? 1 : player));
    }

    // ------------------------------------------------------------------
    // administrator API
    // ------------------------------------------------------------------

    @AdminRequired
    @GetMapping("/admin/gomoku")
    public String adminGomokuPage() {
        return "admin/gomoku";
    }

    @AdminRequired
    @GetMapping("/api/admin/gomoku/stats")
    @ResponseBody
    public Map<String, Object> stats() {
        return gomokuService.stats();
    }

    @AdminRequired
    @GetMapping("/api/admin/gomoku/rooms")
    @ResponseBody
    public Object rooms() {
        return gomokuService.adminRooms();
    }

    @AdminRequired
    @DeleteMapping("/api/admin/gomoku/rooms/{roomId}")
    @ResponseBody
    public ResponseEntity<Object> deleteRoom(@PathVariable String roomId) {
        return Responses.of(gomokuService.adminDelete(roomId));
    }

    @AdminRequired
    @PostMapping("/api/admin/gomoku/rooms/clear-inactive")
    @ResponseBody
    public ResponseEntity<Object> clearInactive() {
        return Responses.of(gomokuService.clearInactive());
    }

    private static String string(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Integer toInteger(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
