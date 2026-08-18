package com.example.newsagent.recommendation;

public enum MultiRecallStatus {
    SUCCESS("success"),
    PARTIAL_SUCCESS("partial_success"),
    NO_MATCH("no_match"),
    ERROR("error");

    private final String wireValue;

    MultiRecallStatus(String wireValue) {
        this.wireValue = wireValue;
    }

    public String wireValue() {
        return wireValue;
    }
}
