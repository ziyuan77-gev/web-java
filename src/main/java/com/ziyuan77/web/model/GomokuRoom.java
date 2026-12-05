package com.ziyuan77.web.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory state of one Gomoku (five in a row) room.
 */
public class GomokuRoom {

    public static final int SIZE = 15;

    private final String id;
    private final int[][] board = new int[SIZE][SIZE];
    private final Map<Integer, Integer> scores = new LinkedHashMap<>();
    private final Map<Integer, Boolean> players = new LinkedHashMap<>();
    private final List<Map<String, Object>> history = new ArrayList<>();
    private final List<String> spectators = new ArrayList<>();

    private int turn = 1;
    private Map<String, Object> lastMove;
    private boolean allowUndo;
    private boolean allowSurrender = true;

    public GomokuRoom(String id) {
        this.id = id;
        scores.put(1, 0);
        scores.put(2, 0);
        players.put(1, false);
        players.put(2, false);
    }

    public String getId() {
        return id;
    }

    public int[][] getBoard() {
        return board;
    }

    public List<List<Integer>> boardAsList() {
        List<List<Integer>> rows = new ArrayList<>(SIZE);
        for (int[] row : board) {
            List<Integer> copy = new ArrayList<>(SIZE);
            for (int value : row) {
                copy.add(value);
            }
            rows.add(copy);
        }
        return rows;
    }

    public Map<Integer, Integer> getScores() {
        return scores;
    }

    public Map<Integer, Boolean> getPlayers() {
        return players;
    }

    public int playerCount() {
        return (int) players.values().stream().filter(Boolean::booleanValue).count();
    }

    public boolean isPlayerSeated(int player) {
        return Boolean.TRUE.equals(players.get(player));
    }

    public void seat(int player) {
        players.put(player, true);
    }

    public List<Map<String, Object>> getHistory() {
        return history;
    }

    public List<String> getSpectators() {
        return spectators;
    }

    public int getTurn() {
        return turn;
    }

    public void setTurn(int turn) {
        this.turn = turn;
    }

    public Map<String, Object> getLastMove() {
        return lastMove;
    }

    public void setLastMove(Map<String, Object> lastMove) {
        this.lastMove = lastMove;
    }

    public boolean isAllowUndo() {
        return allowUndo;
    }

    public void setAllowUndo(boolean allowUndo) {
        this.allowUndo = allowUndo;
    }

    public boolean isAllowSurrender() {
        return allowSurrender;
    }

    public void setAllowSurrender(boolean allowSurrender) {
        this.allowSurrender = allowSurrender;
    }

    public void resetBoard() {
        for (int x = 0; x < SIZE; x++) {
            for (int y = 0; y < SIZE; y++) {
                board[x][y] = 0;
            }
        }
        turn = 1;
        lastMove = null;
    }
}
