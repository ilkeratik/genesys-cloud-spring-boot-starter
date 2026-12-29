package com.ilkeratik.genesys.logging;

import feign.Logger;
import feign.Request;
import feign.Response;
import feign.Util;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import org.slf4j.LoggerFactory;

/**
 * Custom Feign logger that safely works at {@link Logger.Level#FULL} by redacting
 * credentials and tokens from headers and bodies before writing to SLF4J.
 */
public class SanitizingFeignLogger extends Logger {

    private static final org.slf4j.Logger log = LoggerFactory.getLogger(SanitizingFeignLogger.class);
    private static final long SLOW_CALL_THRESHOLD_MS = 2000L;

    private final boolean logBodies;
    private final int maxBodyLength;

    public SanitizingFeignLogger(boolean logBodies, int maxBodyLength) {
        this.logBodies = logBodies;
        this.maxBodyLength = maxBodyLength;
    }

    @Override
    protected void log(String configKey, String format, Object... args) {
        if (log.isDebugEnabled()) {
            log.debug("[{}] {}", configKey, String.format(format, args));
        }
    }

    @Override
    protected void logRequest(String configKey, Level logLevel, Request request) {
        if (logLevel == Level.NONE) {
            return;
        }
        Map<String, String> safeHeaders = SensitiveDataMasker.maskHeaders(request.headers());
        if (log.isDebugEnabled()) {
            String body = "";
            if (logBodies && request.body() != null && request.body().length > 0) {
                String decoded = new String(request.body(), request.charset() != null ? request.charset() : StandardCharsets.UTF_8);
                body = SensitiveDataMasker.maskAndTruncateBody(decoded, maxBodyLength);
            }
            log.debug("Genesys HTTP OUT -> {} {} {} headers={} body={}",
                    configKey, request.httpMethod(), request.url(), safeHeaders, body);
        } else {
            log.info("Genesys HTTP OUT -> {} {} {}", configKey, request.httpMethod(), request.url());
        }
    }

    @Override
    protected Response logAndRebufferResponse(String configKey, Level logLevel, Response response, long elapsedTime)
            throws IOException {
        if (logLevel == Level.NONE) {
            return response;
        }
        int status = response.status();
        String ininCorrelationId = firstHeader(response.headers(), "inin-correlation-id");
        String rlCount = firstHeader(response.headers(), "inin-ratelimit-count");
        String rlAllowed = firstHeader(response.headers(), "inin-ratelimit-allowed");
        String rlReset = firstHeader(response.headers(), "inin-ratelimit-reset");

        byte[] bodyData = null;
        String safeBody = "";
        if (response.body() != null && status != 204 && status != 205) {
            bodyData = Util.toByteArray(response.body().asInputStream());
            if (logBodies && bodyData.length > 0 && log.isDebugEnabled()) {
                safeBody = SensitiveDataMasker.maskAndTruncateBody(
                        new String(bodyData, StandardCharsets.UTF_8), maxBodyLength);
            }
        }

        if (status >= 400 || elapsedTime >= SLOW_CALL_THRESHOLD_MS) {
            log.warn("Genesys HTTP IN <- {} status={} elapsedMs={} ininCorrelationId={} rateLimit={}/{} reset={}s",
                    configKey, status, elapsedTime, ininCorrelationId, rlCount, rlAllowed, rlReset);
        } else {
            log.info("Genesys HTTP IN <- {} status={} elapsedMs={} ininCorrelationId={} rateLimit={}/{} reset={}s",
                    configKey, status, elapsedTime, ininCorrelationId, rlCount, rlAllowed, rlReset);
        }

        if (log.isDebugEnabled()) {
            log.debug("Genesys HTTP IN details <- {} status={} headers={} body={}",
                    configKey, status, SensitiveDataMasker.maskHeaders(response.headers()), safeBody);
        }

        return bodyData != null ? response.toBuilder().body(bodyData).build() : response;
    }

    private String firstHeader(Map<String, Collection<String>> headers, String target) {
        if (headers == null) {
            return "-";
        }
        String normalized = target.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, Collection<String>> entry : headers.entrySet()) {
            if (entry.getKey() != null && entry.getKey().toLowerCase(Locale.ROOT).equals(normalized)) {
                Collection<String> values = entry.getValue();
                if (values != null && !values.isEmpty()) {
                    return values.iterator().next();
                }
            }
        }
        return "-";
    }
}
