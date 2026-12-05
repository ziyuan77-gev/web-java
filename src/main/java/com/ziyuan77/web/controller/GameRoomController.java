package com.ziyuan77.web.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import com.ziyuan77.web.service.CheckersService;
import com.ziyuan77.web.service.GoService;
import com.ziyuan77.web.service.XiangqiService;
import com.ziyuan77.web.util.Responses;

/**
 * Room endpoints of the three remaining board games (xiangqi, checkers and go).
 * The moves themselves travel over the WebSocket connection.
 */
@RestController
public class GameRoomController {

    private final XiangqiService xiangqiService;
    private final CheckersService checkersService;
    private final GoService goService;

    public GameRoomController(XiangqiService xiangqiService, CheckersService checkersService,
                              GoService goService) {
        this.xiangqiService = xiangqiService;
        this.checkersService = checkersService;
        this.goService = goService;
    }

    // ---------------------------- xiangqi ----------------------------

    @PostMapping("/create_xiangqi_game")
    @ResponseBody
    public ResponseEntity<Object> createXiangqi(@RequestBody(required = false) Map<String, Object> body) {
        return Responses.of(xiangqiService.create(body == null ? null : string(body.get("room"))));
    }

    @PostMapping("/join_xiangqi_game")
    @ResponseBody
    public ResponseEntity<Object> joinXiangqi(@RequestBody(required = false) Map<String, Object> body) {
        return Responses.of(xiangqiService.join(body == null ? null : string(body.get("room"))));
    }

    @PostMapping("/close_xiangqi_game")
    @ResponseBody
    public ResponseEntity<Object> closeXiangqi(@RequestBody(required = false) Map<String, Object> body) {
        return Responses.of(xiangqiService.close(body == null ? null : string(body.get("room"))));
    }

    // ---------------------------- checkers ----------------------------

    @PostMapping("/create_checkers_game")
    @ResponseBody
    public ResponseEntity<Object> createCheckers(@RequestBody(required = false) Map<String, Object> body) {
        return Responses.of(checkersService.create(body == null ? null : string(body.get("room"))));
    }

    @PostMapping("/join_checkers_game")
    @ResponseBody
    public ResponseEntity<Object> joinCheckers(@RequestBody(required = false) Map<String, Object> body) {
        return Responses.of(checkersService.join(body == null ? null : string(body.get("room"))));
    }

    // ------------------------------- go -------------------------------

    @PostMapping("/create_go_game")
    @ResponseBody
    public ResponseEntity<Object> createGo(@RequestBody(required = false) Map<String, Object> body) {
        String room = body == null ? null : string(body.get("room"));
        boolean vsAi = body != null && Boolean.parseBoolean(String.valueOf(body.get("vs_ai")));
        return Responses.of(goService.create(room, vsAi));
    }

    @PostMapping("/join_go_game")
    @ResponseBody
    public ResponseEntity<Object> joinGo(@RequestBody(required = false) Map<String, Object> body) {
        return Responses.of(goService.join(body == null ? null : string(body.get("room"))));
    }

    private static String string(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
