package com.ilkeratik.genesys.error;

public final class GenesysNotFoundException extends GenesysApiException {
    public GenesysNotFoundException(String message, String errorCode, String correlationId, String contextId) {
        super(message, 404, errorCode, correlationId, contextId, false);
    }
}
