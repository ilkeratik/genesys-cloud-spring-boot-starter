package com.ilkeratik.genesys.error;

public final class GenesysUnexpectedStatusException extends GenesysApiException {
    public GenesysUnexpectedStatusException(
            String message,
            int httpStatus,
            String errorCode,
            String correlationId,
            String contextId
    ) {
        super(message, httpStatus, errorCode, correlationId, contextId, false);
    }
}
