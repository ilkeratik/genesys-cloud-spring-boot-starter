package com.ilkeratik.genesys.logging;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SensitiveDataMaskerTest {

    @Test
    void masksSensitiveHeadersCaseInsensitively() {
        Map<String, Collection<String>> headers = new LinkedHashMap<>();
        headers.put("Authorization", List.of("Bearer super-secret-token"));
        headers.put("proxy-authorization", List.of("Basic abc123"));
        headers.put("Cookie", List.of("session=xyz"));
        headers.put("Set-Cookie", List.of("sid=999; HttpOnly"));
        headers.put("X-Api-Key", List.of("key-123"));
        headers.put("ININ-Correlation-Id", List.of("corr-42"));

        Map<String, String> masked = SensitiveDataMasker.maskHeaders(headers);

        assertThat(masked.get("Authorization")).isEqualTo(SensitiveDataMasker.REDACTED);
        assertThat(masked.get("proxy-authorization")).isEqualTo(SensitiveDataMasker.REDACTED);
        assertThat(masked.get("Cookie")).isEqualTo(SensitiveDataMasker.REDACTED);
        assertThat(masked.get("Set-Cookie")).isEqualTo(SensitiveDataMasker.REDACTED);
        assertThat(masked.get("X-Api-Key")).isEqualTo(SensitiveDataMasker.REDACTED);
        assertThat(masked.get("ININ-Correlation-Id")).isEqualTo("corr-42");
    }

    @Test
    void masksJsonAndFormSecretsAndTruncatesLongBodies() {
        String json = "{\"access_token\":\"tok_live_123\",\"client_secret\":\"sec_456\",\"token_type\":\"bearer\"}";
        String maskedJson = SensitiveDataMasker.maskAndTruncateBody(json, 200);
        assertThat(maskedJson)
                .doesNotContain("tok_live_123")
                .doesNotContain("sec_456")
                .contains("\"access_token\":\"[REDACTED]\"")
                .contains("\"client_secret\":\"[REDACTED]\"")
                .contains("\"token_type\":\"bearer\"");

        String form = "grant_type=client_credentials&client_secret=mysecret&password=pw";
        String maskedForm = SensitiveDataMasker.maskAndTruncateBody(form, 200);
        assertThat(maskedForm)
                .doesNotContain("mysecret")
                .doesNotContain("pw")
                .contains("client_secret=[REDACTED]")
                .contains("password=[REDACTED]");

        String longBody = "x".repeat(120);
        String truncated = SensitiveDataMasker.maskAndTruncateBody(longBody, 50);
        assertThat(truncated).startsWith("x".repeat(50)).contains("[truncated 70 chars]");
    }
}
