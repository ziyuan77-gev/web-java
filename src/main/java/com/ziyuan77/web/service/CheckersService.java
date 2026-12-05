package com.ziyuan77.web.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.ziyuan77.web.model.ApiResult;
import com.ziyuan77.web.model.CheckersRoom;
import com.ziyuan77.web.util.DateTimes;
import com.ziyuan77.web.ws.SocketHub;

/**
 * Checkers room handling.  As in the Flask implementation the movement rules are
 * enforced client side; the server keeps the authoritative board so both players
 * see the same position.
 */
@Service
public class CheckersService {

    private final Map<String, CheckersRoom> rooms = new ConcurrentHashMap<>();
    private final SocketHub hub;

    public CheckersService(SocketHub hub) {
        this.hub = hub;
    }

    public Map<String, CheckersRoom> rooms() {
        return rooms;
    }

    /** {@code POST /create_checkers_game}. */
    public ApiResult create(String roomId) {
        if (roomId == null || roomId.isBlank()) {
            return ApiResult.error(400, "房间号不能为空");
        }
        if (rooms.containsKey(roomId)) {
            return ApiResult.error(400, "房间已存在");
        }
        CheckersRoom room = new CheckersRoom(roomId);
        room.setPlayerRed(true);
        rooms.put(roomId, room);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("message", "创建成功");
        payload.put("player", "red");
        return ApiResult.ok(payload);
    }

    /** {@code POST /join_checkers_game}. */
    public ApiResult join(String roomId) {
        if (roomId == null || roomId.isBlank()) {
            return ApiResult.error(400, "房间号不能为空");
        }
        CheckersRoom room = rooms.get(roomId);
        if (room == null) {
            return ApiResult.error(404, "房间不存在");
        }
        if (room.isPlayerBlack()) {
            return ApiResult.error(400, "房间已满");
        }
        room.setPlayerBlack(true);
        hub.toRoom(roomId, "player_joined",
                Map.of("message", "对手已加入游戏", "timestamp", DateTimes.time()));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("message", "加入成功");
        payload.put("player", "black");
        return ApiResult.ok(payload);
    }

    /** {@code socket event: make_checkers_move}. */
    public void applyMove(String roomId, String pieceId, Integer fromX, Integer fromY,
                          Integer toX, Integer toY, List<String> capturedPieces) {
        CheckersRoom room = rooms.get(roomId);
        if (room == null || pieceId == null || toX == null || toY == null) {
            return;
        }
        Map<String, Integer> position = room.getBoard().get(pieceId);
        if (position == null) {
            return;
        }
        position.put("x", toX);
        position.put("y", toY);

        if (capturedPieces != null) {
            for (String captured : capturedPieces) {
                if (captured != null) {
                    room.getBoard().remove(captured);
                }
            }
        }

        if (pieceId.startsWith("red_") && toX == 7) {
            room.getKings().add(pieceId);
        } else if (pieceId.startsWith("black_") && toX == 0) {
            room.getKings().add(pieceId);
        }

        room.toggleTurn();
        Map<String, Object> lastMove = new LinkedHashMap<>();
        lastMove.put("piece", pieceId);
        lastMove.put("from", List.of(fromX == null ? -1 : fromX, fromY == null ? -1 : fromY));
        lastMove.put("to", List.of(toX, toY));
        lastMove.put("captured", capturedPieces == null ? List.of() : capturedPieces);
        room.setLastMove(lastMove);

        long redPieces = room.getBoard().keySet().stream().filter(id -> id.startsWith("red_")).count();
        long blackPieces = room.getBoard().keySet().stream().filter(id -> id.startsWith("black_")).count();

        if (redPieces == 0 || blackPieces == 0) {
            String winner = redPieces == 0 ? "black" : "red";
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("winner", winner);
            payload.put("board", room.getBoard());
            payload.put("kings", List.copyOf(room.getKings()));
            hub.toRoom(roomId, "game_over", payload);
        } else {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("board", room.getBoard());
            payload.put("turn", room.getTurn());
            payload.put("lastMove", room.getLastMove());
            payload.put("kings", List.copyOf(room.getKings()));
            hub.toRoom(roomId, "update_checkers_board", payload);
        }
    }
}
