package com.ziyuan77.web.util;

import org.springframework.http.ResponseEntity;

import com.ziyuan77.web.model.ApiResult;

/**
 * Turns the {@link ApiResult} values returned by the services into Spring
 * {@link ResponseEntity} instances.
 */
public final class Responses {

    private Responses() {
    }

    public static ResponseEntity<Object> of(ApiResult result) {
        return ResponseEntity.status(result.status()).body(result.body());
    }
}
