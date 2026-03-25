package com.busnexus.common;

public final class ErrorCode {
    public static final String VALIDATION_ERROR = "VALIDATION_ERROR";
    public static final String AUTH_FAILED = "AUTH_FAILED";
    public static final String FORBIDDEN = "FORBIDDEN";
    public static final String NOT_FOUND = "NOT_FOUND";
    public static final String WORKFLOW_TRANSITION_INVALID = "WORKFLOW_TRANSITION_INVALID";
    public static final String INTEGRATION_PARSE_ERROR = "INTEGRATION_PARSE_ERROR";
    public static final String QUEUE_PUBLISH_ERROR = "QUEUE_PUBLISH_ERROR";
    public static final String INTERNAL_ERROR = "INTERNAL_ERROR";

    private ErrorCode() {
    }
}
