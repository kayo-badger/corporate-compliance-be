package com.fw.finora.helper.constant;

public enum ResponseStatus {

    SUCCESS("S0000", "SUCCESS"),
    FAILURE("S0001", "FAILURE"),
    CREATED("S0002", "CREATED"),
    AMBIGUOUS("S0003", "Ambiguous"),
    BAD_REQUEST("S0004", "Bad Request"),
    UNAUTHORIZED("S0005", "Unauthorized"),
    UNAUTHORIZED_USER("S0006", "Un-authorized User"),
    INTERNAL_SERVER_ERROR("S0007", "Internal Server Error"),
    INSUFFICIENT_BALANCE("S0008", "Insufficient Balance"),
    NOT_FOUND("S0009", "Not Found"),
    EXPIRED("S0010", "Reference Number Expired"),
    ACCESS_DENIED("S0011", "Access_denied"),
    METHOD_NOT_ALLOWED("S0011", "Method Not Allowed"),
    CONFLICT("S0012", "Conflict");

    private String key;
    private String value;

    ResponseStatus() {

    }

    ResponseStatus(String key, String value) {
        this.key = key;
        this.value = value;
    }
}
