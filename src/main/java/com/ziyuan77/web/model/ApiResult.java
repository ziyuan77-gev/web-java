package com.ziyuan77.web.model;

/**
 * A JSON response body together with the HTTP status code it must be sent with.
 *
 * <p>The Flask views frequently return a payload together with a non 200 status
 * (e.g. {@code return jsonify(error="房间不存在"), 404}); this type keeps both
 * pieces of information together so the controllers stay trivial.</p>
 */
public record ApiResult(Object body, int status) {

    public static ApiResult ok(Object body) {
        return new ApiResult(body, 200);
    }

    public static ApiResult created(Object body) {
        return new ApiResult(body, 201);
    }

    public static ApiResult of(int status, Object body) {
        return new ApiResult(body, status);
    }

    public static ApiResult error(int status, String message) {
        return new ApiResult(java.util.Map.of("error", message), status);
    }
}
