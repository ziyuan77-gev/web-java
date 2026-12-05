package com.ziyuan77.web.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.ziyuan77.web.config.AppProperties;
import com.ziyuan77.web.model.ApiResult;
import com.ziyuan77.web.model.GoRoom;
import com.ziyuan77.web.ws.SocketHub;

/**
 * Go game logic: captures, ko and suicide rules plus a small built-in engine.
 *
 * <p>The Flask implementation shelled out to the {@code gnugo} binary.  To keep
 * the Java port self contained the AI is implemented here: it plays the empty
 * point with the best simple heuristics (captures first, then shapes close to
 * the last move) and falls back to an "away from own eyes" random choice.</p>
 */
@Service
public class GoService {

    private static final int EMPTY = 0;
    private static final int BLACK = 1;
    private static final int WHITE = 2;
    private static final int[][] NEIGHBOURS = {{0, 1}, {1, 0}, {0, -1}, {-1, 0}};

    private final Map<String, GoRoom> rooms = new ConcurrentHashMap<>();
    private final SocketHub hub;
    private final AppProperties properties;

    public GoService(SocketHub hub, AppProperties properties) {
        this.hub = hub;
        this.properties = properties;
    }

    public Map<String, GoRoom> rooms() {
        return rooms;
    }

    public GoRoom room(String id) {
        return rooms.get(id);
    }

    public ApiResult create(String roomId, boolean vsAi) {
        if (roomId == null || roomId.isBlank()) {
            return ApiResult.error(400, "房间号不能为空");
        }
        if (rooms.containsKey(roomId)) {
            return ApiResult.error(400, "房间已存在");
        }
        GoRoom room = new GoRoom(roomId);
        room.setPlayerBlack(true);
        room.setVsAi(vsAi);
        room.setAiColor(vsAi ? "white" : null);
        rooms.put(roomId, room);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("message", "创建成功");
        payload.put("player", "black");
        payload.put("vs_ai", vsAi);
        return ApiResult.ok(payload);
    }

    /** {@code POST /join_go_game} (missing in Flask, required by go.html). */
    public ApiResult join(String roomId) {
        if (roomId == null || roomId.isBlank()) {
            return ApiResult.error(400, "房间号不能为空");
        }
        GoRoom room = rooms.get(roomId);
        if (room == null) {
            return ApiResult.error(404, "房间不存在");
        }
        if (room.isPlayerWhite()) {
            return ApiResult.error(400, "房间已满");
        }
        room.setPlayerWhite(true);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("message", "加入成功");
        payload.put("player", "white");
        return ApiResult.ok(payload);
    }

    // ------------------------------------------------------------------
    // moves
    // ------------------------------------------------------------------

    /** {@code socket event: make_go_move}. */
    public Map<String, Object> applyMove(String roomId, Integer x, Integer y, String color) {
        GoRoom room = rooms.get(roomId);
        if (room == null) {
            return failure("房间不存在");
        }
        Map<String, Object> result = play(room, x, y, color);
        if (result.containsKey("error")) {
            return result;
        }
        broadcast(room);
        maybePlayAi(room);
        return Map.of("success", true);
    }

    /**
     * Applies one move to the board.  Returns an empty map on success or a map
     * carrying an {@code error} key.
     */
    private Map<String, Object> play(GoRoom room, Integer x, Integer y, String color) {
        if (x == null || y == null) {
            return failure("无效的位置");
        }
        if (!"black".equals(color) && !"white".equals(color)) {
            return failure("无效的颜色");
        }
        if (!color.equals(room.getTurn())) {
            return failure("不是你的回合");
        }
        if (x < 0 || x >= GoRoom.SIZE || y < 0 || y >= GoRoom.SIZE) {
            return failure("无效的位置");
        }
        int[][] board = room.getBoard();
        if (board[x][y] != EMPTY) {
            return failure("该位置已有棋子");
        }
        int[] ko = room.getKo();
        if (ko != null && ko[0] == x && ko[1] == y) {
            return failure("劫争禁手");
        }

        int stone = "black".equals(color) ? BLACK : WHITE;
        int opponent = stone == BLACK ? WHITE : BLACK;
        board[x][y] = stone;

        List<int[]> captured = new ArrayList<>();
        for (int[] dir : NEIGHBOURS) {
            int nx = x + dir[0];
            int ny = y + dir[1];
            if (inside(nx, ny) && board[nx][ny] == opponent) {
                List<int[]> group = connectedGroup(board, nx, ny);
                if (!hasLiberty(board, group)) {
                    captured.addAll(group);
                }
            }
        }
        for (int[] point : captured) {
            board[point[0]][point[1]] = EMPTY;
        }

        List<int[]> ownGroup = connectedGroup(board, x, y);
        if (!hasLiberty(board, ownGroup)) {
            board[x][y] = EMPTY;
            for (int[] point : captured) {
                board[point[0]][point[1]] = opponent;
            }
            return failure("自杀禁手");
        }

        room.getCaptures().merge(color, captured.size(), Integer::sum);
        room.setKo(captured.size() == 1 ? new int[]{captured.get(0)[0], captured.get(0)[1]} : null);

        Map<String, Object> lastMove = new LinkedHashMap<>();
        lastMove.put("x", x);
        lastMove.put("y", y);
        lastMove.put("color", color);
        room.setLastMove(lastMove);
        room.getHistory().add(lastMove);
        room.setConsecutivePasses(0);
        room.toggleTurn();
        return Map.of();
    }

    /** {@code socket event: go_pass}. */
    public void pass(String roomId) {
        GoRoom room = rooms.get(roomId);
        if (room == null) {
            return;
        }
        room.setLastMove(null);
        room.setKo(null);
        room.setConsecutivePasses(room.getConsecutivePasses() + 1);
        room.toggleTurn();
        if (room.getConsecutivePasses() >= 2) {
            finishByScore(room);
            return;
        }
        broadcast(room);
    }

    /** {@code socket event: go_resign}. */
    public void resign(String roomId, String color) {
        GoRoom room = rooms.get(roomId);
        if (room == null) {
            return;
        }
        String winner = "black".equals(color) ? "white" : "black";
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("winner", winner);
        payload.put("resign", true);
        payload.put("board", room.boardAsList());
        payload.put("captures", room.getCaptures());
        hub.toRoom(roomId, "game_over", payload);
    }

    /** {@code socket event: go_count} - Chinese style area scoring. */
    public void count(String roomId) {
        GoRoom room = rooms.get(roomId);
        if (room == null) {
            return;
        }
        finishByScore(room);
    }

    private void finishByScore(GoRoom room) {
        Map<String, Double> score = score(room);
        String winner = score.get("black") >= score.get("white") ? "black" : "white";
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("winner", winner);
        payload.put("score", score);
        payload.put("board", room.boardAsList());
        payload.put("captures", room.getCaptures());
        payload.put("counted", true);
        hub.toRoom(room.getId(), "game_over", payload);
    }

    /** Very small area score: stones + empty regions surrounded by one colour. */
    private Map<String, Double> score(GoRoom room) {
        int[][] board = room.getBoard();
        int blackStones = 0;
        int whiteStones = 0;
        boolean[][] visited = new boolean[GoRoom.SIZE][GoRoom.SIZE];
        for (int x = 0; x < GoRoom.SIZE; x++) {
            for (int y = 0; y < GoRoom.SIZE; y++) {
                if (board[x][y] == BLACK) {
                    blackStones++;
                } else if (board[x][y] == WHITE) {
                    whiteStones++;
                }
            }
        }
        int blackTerritory = 0;
        int whiteTerritory = 0;
        for (int x = 0; x < GoRoom.SIZE; x++) {
            for (int y = 0; y < GoRoom.SIZE; y++) {
                if (board[x][y] != EMPTY || visited[x][y]) {
                    continue;
                }
                List<int[]> region = new ArrayList<>();
                Set<Integer> borders = new HashSet<>();
                floodEmpty(board, x, y, visited, region, borders);
                if (borders.size() == 1) {
                    if (borders.contains(BLACK)) {
                        blackTerritory += region.size();
                    } else {
                        whiteTerritory += region.size();
                    }
                }
            }
        }
        room.getTerritory().put("black", blackTerritory);
        room.getTerritory().put("white", whiteTerritory);
        Map<String, Double> score = new LinkedHashMap<>();
        score.put("black", (double) blackStones + blackTerritory
                + room.getCaptures().getOrDefault("black", 0) * 0.0);
        score.put("white", (double) whiteStones + whiteTerritory
                + room.getCaptures().getOrDefault("white", 0) * 0.0);
        return score;
    }

    private void floodEmpty(int[][] board, int startX, int startY, boolean[][] visited,
                            List<int[]> region, Set<Integer> borders) {
        List<int[]> stack = new ArrayList<>();
        stack.add(new int[]{startX, startY});
        visited[startX][startY] = true;
        while (!stack.isEmpty()) {
            int[] point = stack.remove(stack.size() - 1);
            region.add(point);
            for (int[] dir : NEIGHBOURS) {
                int nx = point[0] + dir[0];
                int ny = point[1] + dir[1];
                if (!inside(nx, ny)) {
                    continue;
                }
                if (board[nx][ny] == EMPTY) {
                    if (!visited[nx][ny]) {
                        visited[nx][ny] = true;
                        stack.add(new int[]{nx, ny});
                    }
                } else {
                    borders.add(board[nx][ny]);
                }
            }
        }
    }

    private void broadcast(GoRoom room) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("board", room.boardAsList());
        payload.put("turn", room.getTurn());
        payload.put("lastMove", room.getLastMove());
        payload.put("captures", room.getCaptures());
        payload.put("territory", room.getTerritory());
        payload.put("vs_ai", room.isVsAi());
        payload.put("ai_color", room.getAiColor());
        hub.toRoom(room.getId(), "update_go_board", payload);
    }

    // ------------------------------------------------------------------
    // built-in AI
    // ------------------------------------------------------------------

    private void maybePlayAi(GoRoom room) {
        if (!room.isVsAi() || room.getAiColor() == null) {
            return;
        }
        if (!room.getAiColor().equals(room.getTurn())) {
            return;
        }
        int[] move = chooseAiMove(room);
        if (move == null) {
            pass(room.getId());
            return;
        }
        Map<String, Object> result = play(room, move[0], move[1], room.getAiColor());
        if (result.containsKey("error")) {
            pass(room.getId());
            return;
        }
        broadcast(room);
    }

    private int[] chooseAiMove(GoRoom room) {
        int[][] board = room.getBoard();
        String aiColor = room.getAiColor();
        String opponentColor = "black".equals(aiColor) ? "white" : "black";
        int aiStone = "black".equals(aiColor) ? BLACK : WHITE;

        int[] best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        int aiLevel = Math.max(1, Math.min(10, properties.getGoAiLevel()));
        java.util.Random random = new java.util.Random();

        Map<String, Object> last = room.getLastMove();
        int lastX = last == null ? GoRoom.SIZE / 2 : (Integer) last.get("x");
        int lastY = last == null ? GoRoom.SIZE / 2 : (Integer) last.get("y");

        for (int x = 0; x < GoRoom.SIZE; x++) {
            for (int y = 0; y < GoRoom.SIZE; y++) {
                if (board[x][y] != EMPTY) {
                    continue;
                }
                double score = evaluate(room, x, y, aiStone, opponentColor, lastX, lastY);
                score += random.nextDouble() * (11 - aiLevel) * 0.5;
                if (score > bestScore) {
                    bestScore = score;
                    best = new int[]{x, y};
                }
            }
        }
        return best;
    }

    private double evaluate(GoRoom room, int x, int y, int aiStone, String opponentColor,
                            int lastX, int lastY) {
        int[][] board = room.getBoard();
        double score = 0;
        int opponentStone = aiStone == BLACK ? WHITE : BLACK;

        // prefer points close to the last move / centre
        score += 6 - (Math.abs(x - lastX) + Math.abs(y - lastY)) * 0.6;
        score += 4 - (Math.abs(x - 9) + Math.abs(y - 9)) * 0.25;

        boolean capturesSomething = false;
        for (int[] dir : NEIGHBOURS) {
            int nx = x + dir[0];
            int ny = y + dir[1];
            if (!inside(nx, ny)) {
                continue;
            }
            if (board[nx][ny] == opponentStone) {
                board[x][y] = aiStone;
                List<int[]> group = connectedGroup(board, nx, ny);
                if (!hasLiberty(board, group)) {
                    score += 25 * group.size();
                    capturesSomething = true;
                }
                board[x][y] = EMPTY;
            } else if (board[nx][ny] == aiStone) {
                score += 3;
            } else {
                score += 0.6;
            }
        }

        // avoid self-atari / suicide
        board[x][y] = aiStone;
        List<int[]> own = connectedGroup(board, x, y);
        if (!hasLiberty(board, own)) {
            board[x][y] = EMPTY;
            return Double.NEGATIVE_INFINITY;
        }
        if (!capturesSomething && liberties(board, own) == 1) {
            score -= 15;
        }
        board[x][y] = EMPTY;
        return score;
    }

    private int liberties(int[][] board, List<int[]> group) {
        Set<Long> points = new HashSet<>();
        for (int[] stone : group) {
            for (int[] dir : NEIGHBOURS) {
                int nx = stone[0] + dir[0];
                int ny = stone[1] + dir[1];
                if (inside(nx, ny) && board[nx][ny] == EMPTY) {
                    points.add((long) nx * 100 + ny);
                }
            }
        }
        return points.size();
    }

    // ------------------------------------------------------------------
    // board helpers
    // ------------------------------------------------------------------

    private static boolean inside(int x, int y) {
        return x >= 0 && x < GoRoom.SIZE && y >= 0 && y < GoRoom.SIZE;
    }

    static List<int[]> connectedGroup(int[][] board, int x, int y) {
        List<int[]> group = new ArrayList<>();
        if (!inside(x, y) || board[x][y] == EMPTY) {
            return group;
        }
        int color = board[x][y];
        boolean[][] seen = new boolean[GoRoom.SIZE][GoRoom.SIZE];
        List<int[]> stack = new ArrayList<>();
        stack.add(new int[]{x, y});
        seen[x][y] = true;
        while (!stack.isEmpty()) {
            int[] point = stack.remove(stack.size() - 1);
            group.add(point);
            for (int[] dir : NEIGHBOURS) {
                int nx = point[0] + dir[0];
                int ny = point[1] + dir[1];
                if (inside(nx, ny) && !seen[nx][ny] && board[nx][ny] == color) {
                    seen[nx][ny] = true;
                    stack.add(new int[]{nx, ny});
                }
            }
        }
        return group;
    }

    static boolean hasLiberty(int[][] board, List<int[]> group) {
        for (int[] stone : group) {
            for (int[] dir : NEIGHBOURS) {
                int nx = stone[0] + dir[0];
                int ny = stone[1] + dir[1];
                if (inside(nx, ny) && board[nx][ny] == EMPTY) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Map<String, Object> failure(String message) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("error", message);
        return payload;
    }
}
