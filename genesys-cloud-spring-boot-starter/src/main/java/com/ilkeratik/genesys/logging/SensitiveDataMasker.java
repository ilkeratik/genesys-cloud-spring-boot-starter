package com.ilkeratik.genesys.logging;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class SensitiveDataMasker {

    public static final String REDACTED = "[REDACTED]";

    private static final Set<String> SENSITIVE_HEADERS = Set.of(
            "authorization",
            "proxy-authorization",
            "cookie",
            "set-cookie",
            "x-api-key"
    );

    private static final Pattern JSON_SECRET_PATTERN = Pattern.compile(
            "(\"(?:access_token|refresh_token|client_secret|password|secret)\"\\s*:\\s*\")([^\"]*)(\")",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern FORM_SECRET_PATTERN = Pattern.compile(
            "((?:client_secret|password|access_token|refresh_token)=)([^&\\s]+)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern BEARER_TOKEN_PATTERN = Pattern.compile(
            "(Bearer\\s+)([A-Za-z0-9\\-._~+/]+=*)",
            Pattern.CASE_INSENSITIVE
    );

    private SensitiveDataMasker() {
    }

    public static Map<String, String> maskHeaders(Map<String, Collection<String>> headers) {
        Map<String, String> masked = new LinkedHashMap<>();
        if (headers == null || headers.isEmpty()) {
            return masked;
        }
        headers.forEach((key, values) -> {
            if (key == null) {
                return;
            }
            String lower = key.toLowerCase(Locale.ROOT);
            if (SENSITIVE_HEADERS.contains(lower)) {
                masked.put(key, REDACTED);
            } else {
                masked.put(key, values == null ? "" : String.join(",", values));
            }
        });
        return masked;
    }

    public static String maskInlineSecrets(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        String sanitized = JSON_SECRET_PATTERN.matcher(text).replaceAll("$1" + REDACTED + "$3");
        sanitized = FORM_SECRET_PATTERN.matcher(sanitized).replaceAll("$1" + REDACTED);
        return BEARER_TOKEN_PATTERN.matcher(sanitized).replaceAll("$1" + REDACTED);
    }

    public static String maskAndTruncateBody(String rawBody, int maxLength) {
        if (rawBody == null || rawBody.isEmpty()) {
            return "";
        }
        String sanitized = maskInlineSecrets(rawBody);
        if (maxLength > 0 && sanitized.length() > maxLength) {
            int truncated = sanitized.length() - maxLength;
            return sanitized.substring(0, maxLength) + "... [truncated " + truncated + " chars]";
        }
        return sanitized;
    }
}
