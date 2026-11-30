package com.fw.finora.exception;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fw.finora.helper.constant.ResponseStatus;

import java.util.List;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(ResponseStatus code, String message, Map<String, List<String>> fields) {
    public static ApiError of(ResponseStatus code, String message) {
        return new ApiError(code, message, null);
    }
}
