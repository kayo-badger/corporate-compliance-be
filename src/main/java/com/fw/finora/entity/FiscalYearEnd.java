package com.fw.finora.entity;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum FiscalYearEnd {
    ASHADHA31("ASHADHA31", "Ashadha 31"), PAUSH30("PAUSH30", "Paush 30");

    private final String key;
    private final String value;

    FiscalYearEnd(String key, String value) {
        this.key = key;
        this.value = value;
    }

    public static FiscalYearEnd fromKey(String key) {
        for (FiscalYearEnd status : values()) {
            if (status.key.equals(key)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown key: " + key);
    }

    @JsonCreator
    public static FiscalYearEnd fromValue(String value) {
        for (FiscalYearEnd status : values()) {
            if (status.value.equalsIgnoreCase(value)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown value: " + value);
    }

    public String getKey() {
        return key;
    }

    @JsonValue
    public String getValue() {
        return value;
    }


}
