package com.ilkeratik.genesys.error;

public final class GenesysServerException extends GenesysApiException {
    public GenesysServerException(String message, int httpStatus, String errorCode, String correlationId, String contextId) {
        super(message, httpStatus, errorCode, correlationId, contextId, true);
    }
}
