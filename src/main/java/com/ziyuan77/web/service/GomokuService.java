package com.ziyuan77.web.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.ziyuan77.web.model.ApiResult;
import com.ziyuan77.web.model.GomokuRoom;
import com.ziyuan77.web.util.DateTimes;
import com.ziyuan77.web.ws.SocketHub;

/**
 * Gomoku game logic, ported one-to-one from {@code app/routes.py}.
 */
@Service
public class GomokuService {

    private final Map<String, GomokuRoom> rooms = new ConcurrentHashMap<>();
    private final SocketHub hub;

    public GomokuService(SocketHub hub) {
        this.hub = hub;
    }

    public Map<String, GomokuRoom> rooms() {
        return rooms;
    }

    public GomokuRoom room(String id) {
        return rooms.get(id);
    }

    // ------------------------------------------------------------------
    // room lifecycle
    // ------------------------------------------------------------------

    /** {@code POST /create_game} (the dialog used by gomoku.html). */
    public ApiResult createRoom(String roomId, boolean allowUndo, boolean allowSurrender) {
        if (roomId == null || roomId.isBlank()) {
            return ApiResult.error(400, "房间号不能为空");
        }
        if (rooms.containsKey(roomId)) {
            return ApiResult.error(400, "房间已存在");
        }
        GomokuRoom room = new GomokuRoom(roomId);
        room.seat(1);
        room.setAllowUndo(allowUndo);
        room.setAllowSurrender(allowSurrender);
        rooms.put(roomId, room);
        notifyAdmins();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("message", "游戏创建成功");
        payload.put("player", 1);
        payload.put("room", roomId);
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("allow_undo", allowUndo);
        settings.put("allow_surrender", allowSurrender);
        payload.put("settings", settings);
        return ApiResult.ok(payload);
    }

    /** {@code POST /join_game} - the second player always plays white (2). */
    public ApiResult joinRoom(String roomId) {
        if (roomId == null || roomId.isBlank()) {
            return ApiResult.error(400, "房间号不能为空");
        }
        GomokuRoom room = rooms.get(roomId);
        if (room == null) {
            return ApiResult.error(404, "房间不存在");
        }
        if (room.playerCount() >= 2) {
            return ApiResult.error(400, "房间已满");
        }
        room.seat(2);
        notifyAdmins();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("message", "加入游戏成功");
        payload.put("player", 2);
        payload.put("room", roomId);
        return ApiResult.ok(payload);
    }

    /** {@code POST /create_gomoku_game} - the variant used by the admin page. */
    public ApiResult createGomokuGame(String roomId) {
        if (roomId == null || roomId.isBlank()) {
            return ApiResult.error(400, "房间号不能为空");
        }
        if (rooms.containsKey(roomId)) {
            return ApiResult.error(400, "房间已存在");
        }
        GomokuRoom room = new GomokuRoom(roomId);
        room.seat(1);
        room.setAllowUndo(true);
        room.setAllowSurrender(true);
        rooms.put(roomId, room);
        notifyAdmins();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("message", "创建成功");
        payload.put("player", 1);
        return ApiResult.ok(payload);
    }

    /** {@code POST /join_gomoku_game}. */
    public ApiResult joinGomokuGame(String roomId) {
        if (roomId == null || roomId.isBlank()) {
            return ApiResult.error(400, "房间号不能为空");
        }
        GomokuRoom room = rooms.get(roomId);
        if (room == null) {
            return ApiResult.error(404, "房间不存在");
        }
        if (room.isPlayerSeated(2)) {
            return ApiResult.error(400, "房间已满");
        }
        room.seat(2);
        hub.toRoom(roomId, "player_joined",
                Map.of("message", "对手已加入游戏", "timestamp", DateTimes.time()));
        notifyAdmins();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("message", "加入成功");
        payload.put("player", 2);
        return ApiResult.ok(payload);
    }

    /** {@code POST /reset_game}. */
    public ApiResult reset(String roomId) {
        GomokuRoom room = rooms.get(roomId);
        if (room == null) {
            return ApiResult.error(404, "房间不存在");
        }
        room.resetBoard();
        hub.toRoom(roomId, "reset_board", roomId);
        notifyAdmins();
        return ApiResult.ok(Map.of("message", "游戏已重置"));
    }

    /** {@code POST /close_room}. */
    public ApiResult close(String roomId) {
        if (!rooms.containsKey(roomId)) {
            return ApiResult.error(404, "房间不存在");
        }
        rooms.remove(roomId);
        hub.toRoom(roomId, "close_room", roomId);
        notifyAdmins();
        return ApiResult.ok(Map.of("message", "房间已关闭"));
    }

    /** {@code POST /delete_game}. */
    public ApiResult delete(String roomId) {
        if (roomId == null || roomId.isBlank()) {
            return ApiResult.error(400, "房间号不能为空");
        }
        if (!rooms.containsKey(roomId)) {
            return ApiResult.error(404, "房间不存在");
        }
        hub.toRoom(roomId, "game_deleted", Map.of("message", "房间已被删除"));
        rooms.remove(roomId);
        notifyAdmins();
        return ApiResult.ok(Map.of("message", "房间删除成功"));
    }

    /** {@code DELETE /api/admin/gomoku/rooms/{roomId}}. */
    public ApiResult adminDelete(String roomId) {
        if (!rooms.containsKey(roomId)) {
            return ApiResult.error(404, "房间不存在");
        }
        rooms.remove(roomId);
        hub.toRoom(roomId, "game_deleted", Map.of("message", "房间已被管理员删除"));
        notifyAdmins();
        return ApiResult.ok(Map.of("message", "删除成功"));
    }

    /** {@code POST /api/admin/gomoku/rooms/clear-inactive}. */
    public ApiResult clearInactive() {
        List<String> inactive = new ArrayList<>();
        rooms.forEach((id, room) -> {
            if (!room.isPlayerSeated(1) || !room.isPlayerSeated(2)) {
                inactive.add(id);
            }
        });
        for (String id : inactive) {
            rooms.remove(id);
            hub.toRoom(id, "game_deleted", Map.of("message", "非活跃房间已被清理"));
        }
        notifyAdmins();
        return ApiResult.ok(Map.of("message", "已清理 " + inactive.size() + " 个非活跃房间"));
    }

    // ------------------------------------------------------------------
    // moves
    // ------------------------------------------------------------------

    /** {@code POST /make_move}. */
    public ApiResult makeMove(String roomId, Integer x, Integer y, Integer player) {
        if (roomId == null || x == null || y == null || player == null) {
            return ApiResult.error(400, "请求数据不完整");
        }
        GomokuRoom room = rooms.get(roomId);
        if (room == null) {
            return ApiResult.error(404, "房间不存在");
        }
        if (room.getTurn() != player) {
            return ApiResult.error(400, "不是你的回合");
        }
        if (x < 0 || x >= GomokuRoom.SIZE || y < 0 || y >= GomokuRoom.SIZE) {
            return ApiResult.error(400, "无效的坐标");
        }
        int[][] board = room.getBoard();
        if (board[x][y] != 0) {
            return ApiResult.error(400, "该位置已有棋子");
        }

        room.getHistory().add(historySnapshot(room));
        board[x][y] = player;
        Map<String, Object> lastMove = new LinkedHashMap<>();
        lastMove.put("x", x);
        lastMove.put("y", y);
        lastMove.put("player", player);
        room.setLastMove(lastMove);

        if (hasFiveInARow(board, player)) {
            room.getScores().merge(player, 1, Integer::sum);
            room.setTurn(1);
            hub.toRoom(roomId, "update_board", updatePayload(room, 1, lastMove));
            hub.toRoom(roomId, "game_over", gameOverPayload(room, player));
            room.resetBoard();
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("message", "玩家" + player + "获胜!");
            payload.put("board", room.boardAsList());
            payload.put("turn", 1);
            payload.put("last_move", lastMove);
            return ApiResult.ok(payload);
        }

        room.setTurn(3 - player);
        Map<String, Object> payload = updatePayload(room, room.getTurn(), lastMove);
        hub.toRoom(roomId, "update_board", payload);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", "移动成功");
        response.putAll(payload);
        return ApiResult.ok(response);
    }

    /** {@code POST /undo_move}. */
    public ApiResult undo(String roomId) {
        GomokuRoom room = rooms.get(roomId);
        if (room == null) {
            return ApiResult.error(404, "房间不存在");
        }
        if (!room.isAllowUndo()) {
            return ApiResult.error(400, "该房间不允许悔棋");
        }
        if (room.getHistory().isEmpty()) {
            return ApiResult.error(400, "没有可以悔棋的步骤");
        }
        Map<String, Object> previous = room.getHistory().remove(room.getHistory().size() - 1);
        @SuppressWarnings("unchecked")
        List<List<Integer>> board = (List<List<Integer>>) previous.get("board");
        for (int x = 0; x < GomokuRoom.SIZE; x++) {
            for (int y = 0; y < GomokuRoom.SIZE; y++) {
                room.getBoard()[x][y] = board.get(x).get(y);
            }
        }
        room.setTurn((Integer) previous.get("turn"));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("board", room.boardAsList());
        payload.put("turn", room.getTurn());
        hub.toRoom(roomId, "update_board", payload);
        notifyAdmins();
        return ApiResult.ok(Map.of("message", "悔棋成功"));
    }

    /** {@code POST /surrender}. */
    public ApiResult surrender(String roomId, Integer player) {
        GomokuRoom room = rooms.get(roomId);
        if (room == null) {
            return ApiResult.error(404, "房间不存在");
        }
        if (!room.isAllowSurrender()) {
            return ApiResult.error(400, "该房间不允许认输");
        }
        int winner = 3 - (player == null ? 1 : player);
        room.getScores().merge(winner, 1, Integer::sum);
        Map<String, Object> payload = gameOverPayload(room, winner);
        payload.put("surrender", true);
        hub.toRoom(roomId, "game_over", payload);
        room.resetBoard();
        notifyAdmins();
        return ApiResult.ok(Map.of("message", "认输成功"));
    }

    // ------------------------------------------------------------------
    // admin views
    // ------------------------------------------------------------------

    public Map<String, Object> stats() {
        int activeRooms = 0;
        int onlinePlayers = 0;
        int spectators = 0;
        for (GomokuRoom room : rooms.values()) {
            if (room.isPlayerSeated(1) && room.isPlayerSeated(2)) {
                activeRooms++;
            }
            if (room.isPlayerSeated(1)) {
                onlinePlayers++;
            }
            if (room.isPlayerSeated(2)) {
                onlinePlayers++;
            }
            spectators += room.getSpectators().size();
        }
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("activeRooms", activeRooms);
        stats.put("onlinePlayers", onlinePlayers);
        stats.put("spectators", spectators);
        return stats;
    }

    public List<Map<String, Object>> adminRooms() {
        List<Map<String, Object>> result = new ArrayList<>();
        rooms.forEach((id, room) -> {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("id", id);
            data.put("player1", room.isPlayerSeated(1) ? "黑方" : "等待中");
            data.put("player2", room.isPlayerSeated(2) ? "白方" : "等待中");
            data.put("spectators", room.getSpectators());
            data.put("status", room.isPlayerSeated(1) && room.isPlayerSeated(2) ? "进行中" : "等待中");
            data.put("board", room.boardAsList());
            data.put("turn", room.getTurn());
            data.put("scores", room.getScores());
            result.add(data);
        });
        return result;
    }

    public void notifyAdmins() {
        if (!hub.hasAdmins()) {
            return;
        }
        hub.toAdmins("admin_stats_update", stats());
        hub.toAdmins("admin_room_update", Map.of());
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private Map<String, Object> updatePayload(GomokuRoom room, int turn, Map<String, Object> lastMove) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("board", room.boardAsList());
        payload.put("turn", turn);
        payload.put("last_move", lastMove);
        return payload;
    }

    private Map<String, Object> gameOverPayload(GomokuRoom room, int winner) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("winner", winner);
        payload.put("board", room.boardAsList());
        payload.put("scores", room.getScores());
        payload.put("turn", 1);
        payload.put("last_move", room.getLastMove());
        return payload;
    }

    private Map<String, Object> historySnapshot(GomokuRoom room) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("board", room.boardAsList());
        snapshot.put("turn", room.getTurn());
        return snapshot;
    }

    public static boolean hasFiveInARow(int[][] board, int player) {
        int[][] directions = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};
        for (int x = 0; x < GomokuRoom.SIZE; x++) {
            for (int y = 0; y < GomokuRoom.SIZE; y++) {
                if (board[x][y] != player) {
                    continue;
                }
                for (int[] dir : directions) {
                    int count = 0;
                    for (int step = 0; step < 5; step++) {
                        int nx = x + step * dir[0];
                        int ny = y + step * dir[1];
                        if (nx >= 0 && nx < GomokuRoom.SIZE && ny >= 0 && ny < GomokuRoom.SIZE
                                && board[nx][ny] == player) {
                            count++;
                        } else {
                            break;
                        }
                    }
                    if (count == 5) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

}
