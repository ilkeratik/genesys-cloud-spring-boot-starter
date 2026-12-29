package com.ilkeratik.genesys.error;

public final class GenesysUnauthorizedException extends GenesysApiException {
    public GenesysUnauthorizedException(String message, String errorCode, String correlationId, String contextId) {
        super(message, 401, errorCode, correlationId, contextId, false);
    }
}
