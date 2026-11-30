package com.fw.finora.helper.constant;

import lombok.Builder;
import lombok.Data;
import org.springframework.web.ErrorResponse;

@Data
@Builder
public class ServerResponse<T> {

    private String message;
    private ResponseStatus status;
    private T data;
    private ErrorResponse error;

    public static <T> ServerResponse<T> successfulResponse(T data, ResponseStatus status, String message) {
        return ServerResponse.<T>builder().message(message).status(status).data(data).error(null).build();
    }

}
