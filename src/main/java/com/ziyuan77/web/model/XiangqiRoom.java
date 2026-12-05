package com.ziyuan77.web.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory state of one Chinese chess (xiangqi) room.
 *
 * <p>The board is stored as {@code pieceId -> {x, y}} exactly like the Python
 * dictionary, because the browser moves DOM nodes by piece id.</p>
 */
public class XiangqiRoom {

    private final String id;
    private final Map<String, Map<String, Integer>> board = new LinkedHashMap<>();
    private final List<String> spectators = new ArrayList<>();
    private final List<Map<String, Object>> history = new ArrayList<>();

    private String turn = "red";
    private boolean playerRed = false;
    private boolean playerBlack = false;
    private Map<String, Object> lastMove;

    public XiangqiRoom(String id) {
        this.id = id;
        board.putAll(initialBoard());
    }

    /** The initial position of all 32 pieces (x = row, y = column). */
    public static Map<String, Map<String, Integer>> initialBoard() {
        Map<String, Map<String, Integer>> pieces = new LinkedHashMap<>();
        pieces.put("red_ju1", point(0, 0));
        pieces.put("red_ma1", point(0, 1));
        pieces.put("red_xiang1", point(0, 2));
        pieces.put("red_shi1", point(0, 3));
        pieces.put("red_shuai", point(0, 4));
        pieces.put("red_shi2", point(0, 5));
        pieces.put("red_xiang2", point(0, 6));
        pieces.put("red_ma2", point(0, 7));
        pieces.put("red_ju2", point(0, 8));
        pieces.put("red_pao1", point(2, 1));
        pieces.put("red_pao2", point(2, 7));
        pieces.put("red_bing1", point(3, 0));
        pieces.put("red_bing2", point(3, 2));
        pieces.put("red_bing3", point(3, 4));
        pieces.put("red_bing4", point(3, 6));
        pieces.put("red_bing5", point(3, 8));

        pieces.put("black_ju1", point(9, 0));
        pieces.put("black_ma1", point(9, 1));
        pieces.put("black_xiang1", point(9, 2));
        pieces.put("black_shi1", point(9, 3));
        pieces.put("black_jiang", point(9, 4));
        pieces.put("black_shi2", point(9, 5));
        pieces.put("black_xiang2", point(9, 6));
        pieces.put("black_ma2", point(9, 7));
        pieces.put("black_ju2", point(9, 8));
        pieces.put("black_pao1", point(7, 1));
        pieces.put("black_pao2", point(7, 7));
        pieces.put("black_zu1", point(6, 0));
        pieces.put("black_zu2", point(6, 2));
        pieces.put("black_zu3", point(6, 4));
        pieces.put("black_zu4", point(6, 6));
        pieces.put("black_zu5", point(6, 8));
        return pieces;
    }

    private static Map<String, Integer> point(int x, int y) {
        Map<String, Integer> point = new LinkedHashMap<>();
        point.put("x", x);
        point.put("y", y);
        return point;
    }

    public String getId() {
        return id;
    }

    public Map<String, Map<String, Integer>> getBoard() {
        return board;
    }

    public List<String> getSpectators() {
        return spectators;
    }

    public List<Map<String, Object>> getHistory() {
        return history;
    }

    public String getTurn() {
        return turn;
    }

    public void setTurn(String turn) {
        this.turn = turn;
    }

    public void toggleTurn() {
        this.turn = "red".equals(turn) ? "black" : "red";
    }

    public boolean isPlayerRed() {
        return playerRed;
    }

    public void setPlayerRed(boolean playerRed) {
        this.playerRed = playerRed;
    }

    public boolean isPlayerBlack() {
        return playerBlack;
    }

    public void setPlayerBlack(boolean playerBlack) {
        this.playerBlack = playerBlack;
    }

    public Map<String, Object> getLastMove() {
        return lastMove;
    }

    public void setLastMove(Map<String, Object> lastMove) {
        this.lastMove = lastMove;
    }
}
