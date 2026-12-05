package com.ziyuan77.web.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory state of one 19x19 go room.
 */
public class GoRoom {

    public static final int SIZE = 19;

    private final String id;
    private final int[][] board = new int[SIZE][SIZE];
    private final List<Map<String, Object>> history = new ArrayList<>();
    private final Map<String, Integer> captures = new LinkedHashMap<>();
    private final Map<String, Integer> territory = new LinkedHashMap<>();

    private String turn = "black";
    private boolean playerBlack = false;
    private boolean playerWhite = false;
    private Map<String, Object> lastMove;
    private int[] ko;
    private boolean vsAi;
    private String aiColor;
    private int consecutivePasses;

    public GoRoom(String id) {
        this.id = id;
        captures.put("black", 0);
        captures.put("white", 0);
        territory.put("black", 0);
        territory.put("white", 0);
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

    public List<Map<String, Object>> getHistory() {
        return history;
    }

    public Map<String, Integer> getCaptures() {
        return captures;
    }

    public Map<String, Integer> getTerritory() {
        return territory;
    }

    public String getTurn() {
        return turn;
    }

    public void setTurn(String turn) {
        this.turn = turn;
    }

    public void toggleTurn() {
        this.turn = "black".equals(turn) ? "white" : "black";
    }

    public boolean isPlayerBlack() {
        return playerBlack;
    }

    public void setPlayerBlack(boolean playerBlack) {
        this.playerBlack = playerBlack;
    }

    public boolean isPlayerWhite() {
        return playerWhite;
    }

    public void setPlayerWhite(boolean playerWhite) {
        this.playerWhite = playerWhite;
    }

    public Map<String, Object> getLastMove() {
        return lastMove;
    }

    public void setLastMove(Map<String, Object> lastMove) {
        this.lastMove = lastMove;
    }

    public int[] getKo() {
        return ko;
    }

    public void setKo(int[] ko) {
        this.ko = ko;
    }

    public boolean isVsAi() {
        return vsAi;
    }

    public void setVsAi(boolean vsAi) {
        this.vsAi = vsAi;
    }

    public String getAiColor() {
        return aiColor;
    }

    public void setAiColor(String aiColor) {
        this.aiColor = aiColor;
    }

    public int getConsecutivePasses() {
        return consecutivePasses;
    }

    public void setConsecutivePasses(int consecutivePasses) {
        this.consecutivePasses = consecutivePasses;
    }
}
