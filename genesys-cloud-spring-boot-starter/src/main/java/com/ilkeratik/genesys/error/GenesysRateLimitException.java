package com.ilkeratik.genesys.error;

public final class GenesysRateLimitException extends GenesysApiException {

    private final Long retryAfterSeconds;
    private final Integer limitCount;
    private final Integer limitAllowed;

    public GenesysRateLimitException(
            String message,
            String errorCode,
            String correlationId,
            String contextId,
            Long retryAfterSeconds,
            Integer limitCount,
            Integer limitAllowed
    ) {
        super(message, 429, errorCode, correlationId, contextId, true);
        this.retryAfterSeconds = retryAfterSeconds;
        this.limitCount = limitCount;
        this.limitAllowed = limitAllowed;
    }

    public Long retryAfterSeconds() {
        return retryAfterSeconds;
    }

    public Integer limitCount() {
        return limitCount;
    }

    public Integer limitAllowed() {
        return limitAllowed;
    }
}
