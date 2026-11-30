package com.fw.finora.exception;

public record ApiResponse<T>(T data, ApiError apiError) {
    public static ApiResponse<Object> fail(ApiError apiError) {
        return new ApiResponse<>(null, apiError);
    }
}
