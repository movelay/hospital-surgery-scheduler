package com.bjzxyy.bed.common;

public record ApiResponse<T>(int code, String error, String message, T data) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(200, null, "ok", data);
    }

    public static ApiResponse<Object> fail(int code, String error, String message, Object data) {
        return new ApiResponse<>(code, error, message, data);
    }
}
