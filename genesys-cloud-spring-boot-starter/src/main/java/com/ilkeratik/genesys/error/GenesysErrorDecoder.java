package com.ilkeratik.genesys.error;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ilkeratik.genesys.logging.SensitiveDataMasker;
import com.ilkeratik.genesys.ratelimit.GenesysRateLimitTracker;
import com.ilkeratik.genesys.ratelimit.RateLimitSnapshot;
import feign.Response;
import feign.Util;
import feign.codec.ErrorDecoder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GenesysErrorDecoder implements ErrorDecoder {

    private static final Logger log = LoggerFactory.getLogger(GenesysErrorDecoder.class);

    private final ObjectMapper objectMapper;
    private final GenesysRateLimitTracker rateLimitTracker;

    public GenesysErrorDecoder(ObjectMapper objectMapper, GenesysRateLimitTracker rateLimitTracker) {
        this.objectMapper = objectMapper;
        this.rateLimitTracker = rateLimitTracker;
    }

    @Override
    public Exception decode(String methodKey, Response response) {
        int status = response.status();
        RateLimitSnapshot snapshot = rateLimitTracker.recordFromHeaders(response.headers(), status);

        String ininCorrelationId = GenesysRateLimitTracker.firstHeader(
                response.headers(), GenesysRateLimitTracker.HEADER_CORRELATION_ID);
        Long retryAfterSeconds = GenesysRateLimitTracker.parseLongHeader(
                response.headers(), GenesysRateLimitTracker.HEADER_RETRY_AFTER);
        Integer limitCount = snapshot != null ? snapshot.count() : null;
        Integer limitAllowed = snapshot != null ? snapshot.allowed() : null;
        if (retryAfterSeconds == null && snapshot != null && snapshot.resetSeconds() != null) {
            retryAfterSeconds = snapshot.resetSeconds();
        }

        GenesysApiErrorPayload payload = readPayload(response);
        String errorCode = payload != null && payload.code() != null ? payload.code() : "genesys.http." + status;
        String contextId = payload != null ? payload.contextId() : null;
        String rawMessage = (payload != null && payload.message() != null && !payload.message().isBlank())
                ? payload.message()
                : "Genesys Cloud API error (HTTP " + status + ") on " + methodKey;
        String message = SensitiveDataMasker.maskInlineSecrets(rawMessage);

        return switch (status) {
            case 400 -> new GenesysBadRequestException(message, errorCode, ininCorrelationId, contextId);
            case 401 -> new GenesysUnauthorizedException(message, errorCode, ininCorrelationId, contextId);
            case 403 -> new GenesysForbiddenException(message, errorCode, ininCorrelationId, contextId);
            case 404 -> new GenesysNotFoundException(message, errorCode, ininCorrelationId, contextId);
            case 429 -> new GenesysRateLimitException(
                    message, errorCode, ininCorrelationId, contextId, retryAfterSeconds, limitCount, limitAllowed);
            default -> status >= 500
                    ? new GenesysServerException(message, status, errorCode, ininCorrelationId, contextId)
                    : new GenesysUnexpectedStatusException(message, status, errorCode, ininCorrelationId, contextId);
        };
    }

    private GenesysApiErrorPayload readPayload(Response response) {
        if (response.body() == null) {
            return null;
        }
        try {
            byte[] bodyBytes = Util.toByteArray(response.body().asInputStream());
            if (bodyBytes.length == 0) {
                return null;
            }
            String json = new String(bodyBytes, StandardCharsets.UTF_8);
            return objectMapper.readValue(json, GenesysApiErrorPayload.class);
        } catch (IOException ex) {
            log.debug("Failed to deserialize Genesys error body (status={}): {}", response.status(), ex.getMessage());
            return null;
        }
    }
}
