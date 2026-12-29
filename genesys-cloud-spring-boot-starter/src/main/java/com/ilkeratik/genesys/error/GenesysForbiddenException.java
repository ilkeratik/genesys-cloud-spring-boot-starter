package com.ilkeratik.genesys.error;

public final class GenesysForbiddenException extends GenesysApiException {
    public GenesysForbiddenException(String message, String errorCode, String correlationId, String contextId) {
        super(message, 403, errorCode, correlationId, contextId, false);
    }
}
