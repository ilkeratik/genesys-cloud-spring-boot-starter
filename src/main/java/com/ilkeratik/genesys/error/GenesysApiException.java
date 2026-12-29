package com.ilkeratik.genesys.error;

public class GenesysApiException extends RuntimeException {

    private final int httpStatus;
    private final String errorCode;
    private final String genesysCorrelationId;
    private final String contextId;
    private final boolean retryable;

    public GenesysApiException(
            String message,
            int httpStatus,
            String errorCode,
            String genesysCorrelationId,
            String contextId,
            boolean retryable
    ) {
        super(message);
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
        this.genesysCorrelationId = genesysCorrelationId;
        this.contextId = contextId;
        this.retryable = retryable;
    }

    public int httpStatus() {
        return httpStatus;
    }

    public String errorCode() {
        return errorCode;
    }

    public String genesysCorrelationId() {
        return genesysCorrelationId;
    }

    public String contextId() {
        return contextId;
    }

    public boolean retryable() {
        return retryable;
    }
}
