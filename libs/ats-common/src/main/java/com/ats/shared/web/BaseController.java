package com.ats.shared.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Optional base class for REST controllers: builds the {@link ApiResponse} envelope so controllers only say
 * which status they answer with. Errors are not built here: throw an exception and
 * {@link GlobalExceptionHandler} turns it into the error envelope.
 */
public abstract class BaseController {

    /** 200 OK with data. */
    protected <T> ApiResponse<T> ok(T data) {
        return ApiResponse.success(HttpStatus.OK.value(), data);
    }

    /** 200 OK with a message for the client and data (may be null). */
    protected <T> ApiResponse<T> ok(String message, T data) {
        return ApiResponse.success(HttpStatus.OK.value(), message, data);
    }

    /** 201 Created with the created resource. */
    protected <T> ResponseEntity<ApiResponse<T>> created(T data) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(HttpStatus.CREATED.value(), data));
    }
}
