package com.ziyuan77.web.model;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * In-memory state of one checkers (draughts) room: 8x8 board, 12 red and 12
 * black pieces, promotion to king tracked through the {@code kings} set.
 */
public class CheckersRoom {

    private final String id;
    private final Map<String, Map<String, Integer>> board = new LinkedHashMap<>();
    private final Set<String> kings = new LinkedHashSet<>();

    private String turn = "red";
    private boolean playerRed = false;
    private boolean playerBlack = false;
    private Map<String, Object> lastMove;

    public CheckersRoom(String id) {
        this.id = id;
        board.putAll(initialBoard());
    }

    public static Map<String, Map<String, Integer>> initialBoard() {
        Map<String, Map<String, Integer>> pieces = new LinkedHashMap<>();
        int[][] red = {{0, 1}, {0, 3}, {0, 5}, {0, 7}, {1, 0}, {1, 2}, {1, 4}, {1, 6},
                {2, 1}, {2, 3}, {2, 5}, {2, 7}};
        int[][] black = {{5, 0}, {5, 2}, {5, 4}, {5, 6}, {6, 1}, {6, 3}, {6, 5}, {6, 7},
                {7, 0}, {7, 2}, {7, 4}, {7, 6}};
        for (int i = 0; i < red.length; i++) {
            pieces.put("red_" + (i + 1), point(red[i][0], red[i][1]));
        }
        for (int i = 0; i < black.length; i++) {
            pieces.put("black_" + (i + 1), point(black[i][0], black[i][1]));
        }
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

    public Set<String> getKings() {
        return kings;
    }

    public String getTurn() {
        return turn;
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
