package com.fw.finora.exception;

import java.util.List;
import java.util.Map;

public class ValidationException extends RuntimeException{

    private final Map<String, List<String>> fields;

    public ValidationException(Map<String, List<String>> fields) {
        super("Some fields need attention");
        this.fields = fields;
    }

    public Map<String, List<String>> getFields() {
        return fields;
    }

    public static ValidationException of(String field, String message) {
        return new ValidationException(Map.of(field, List.of(message)));
    }
}
