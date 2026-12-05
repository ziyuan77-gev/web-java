package com.ziyuan77.web.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.ziyuan77.web.model.ApiResult;
import com.ziyuan77.web.model.XiangqiRoom;
import com.ziyuan77.web.util.DateTimes;
import com.ziyuan77.web.ws.SocketHub;

/**
 * Chinese chess room handling (the move legality rules live in the browser, as
 * they did in the Flask version).
 */
@Service
public class XiangqiService {

    private final Map<String, XiangqiRoom> rooms = new ConcurrentHashMap<>();
    private final SocketHub hub;

    public XiangqiService(SocketHub hub) {
        this.hub = hub;
    }

    public Map<String, XiangqiRoom> rooms() {
        return rooms;
    }

    public XiangqiRoom room(String id) {
        return rooms.get(id);
    }

    /** {@code POST /create_xiangqi_game}. */
    public ApiResult create(String roomId) {
        if (roomId == null || roomId.isBlank()) {
            return ApiResult.error(400, "房间号不能为空");
        }
        if (rooms.containsKey(roomId)) {
            return ApiResult.error(400, "房间已存在");
        }
        XiangqiRoom room = new XiangqiRoom(roomId);
        room.setPlayerRed(true);
        rooms.put(roomId, room);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("message", "创建成功");
        payload.put("player", "red");
        return ApiResult.ok(payload);
    }

    /** {@code POST /join_xiangqi_game}. */
    public ApiResult join(String roomId) {
        if (roomId == null || roomId.isBlank()) {
            return ApiResult.error(400, "房间号不能为空");
        }
        XiangqiRoom room = rooms.get(roomId);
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

    /** {@code POST /close_xiangqi_game}. */
    public ApiResult close(String roomId) {
        if (roomId != null) {
            rooms.remove(roomId);
        }
        return ApiResult.ok(Map.of("status", "success"));
    }

    /** {@code socket event: make_move}. */
    public void applyMove(String roomId, String pieceId, Integer fromX, Integer fromY,
                          Integer toX, Integer toY, String capturedPiece) {
        XiangqiRoom room = rooms.get(roomId);
        if (room == null || pieceId == null || toX == null || toY == null) {
            return;
        }
        Map<String, Integer> position = room.getBoard().get(pieceId);
        if (position == null) {
            return;
        }
        position.put("x", toX);
        position.put("y", toY);
        if (capturedPiece != null && !capturedPiece.isBlank()) {
            room.getBoard().remove(capturedPiece);
        }
        room.toggleTurn();

        Map<String, Object> lastMove = new LinkedHashMap<>();
        lastMove.put("piece", pieceId);
        lastMove.put("from", List.of(fromX == null ? -1 : fromX, fromY == null ? -1 : fromY));
        lastMove.put("to", List.of(toX, toY));
        room.setLastMove(lastMove);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("piece", pieceId);
        payload.put("fromX", fromX);
        payload.put("fromY", fromY);
        payload.put("toX", toX);
        payload.put("toY", toY);
        payload.put("turn", room.getTurn());
        payload.put("capturedPiece", capturedPiece);
        hub.toRoom(roomId, "update_board", payload);
    }

    /** {@code socket event: player_left}. */
    public void playerLeft(String roomId, String sessionId) {
        if (roomId == null) {
            return;
        }
        hub.toRoom(roomId, "opponent_left", null, sessionId);
        rooms.remove(roomId);
    }
}
