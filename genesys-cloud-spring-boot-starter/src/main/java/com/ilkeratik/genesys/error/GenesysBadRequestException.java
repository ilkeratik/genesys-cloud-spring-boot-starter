package com.ilkeratik.genesys.error;

public final class GenesysBadRequestException extends GenesysApiException {
    public GenesysBadRequestException(String message, String errorCode, String correlationId, String contextId) {
        super(message, 400, errorCode, correlationId, contextId, false);
    }
}
