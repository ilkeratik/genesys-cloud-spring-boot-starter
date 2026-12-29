package com.ilkeratik.genesys.logging;

import static org.assertj.core.api.Assertions.assertThat;

import feign.Logger;
import feign.Request;
import feign.Response;
import feign.Util;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SanitizingFeignLoggerTest {

    @Test
    void rebuffersResponseBodyWithoutDataLoss() throws IOException {
        SanitizingFeignLogger logger = new SanitizingFeignLogger(true, 64);
        String payload = "{\"access_token\":\"top-secret\",\"data\":\"" + "a".repeat(100) + "\"}";

        Request request = Request.create(
                Request.HttpMethod.POST,
                "https://login.mypurecloud.ie/oauth/token",
                Map.of("Authorization", List.of("Basic secret")),
                "grant_type=client_credentials".getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8,
                null
        );

        Response original = Response.builder()
                .status(200)
                .reason("OK")
                .request(request)
                .headers(Map.<String, Collection<String>>of(
                        "ININ-Correlation-Id", List.of("corr-1"),
                        "inin-ratelimit-count", List.of("5"),
                        "inin-ratelimit-allowed", List.of("1000"),
                        "inin-ratelimit-reset", List.of("55")
                ))
                .body(payload, StandardCharsets.UTF_8)
                .build();

        logger.logRequest("GenesysAuthClient#fetchToken", Logger.Level.FULL, request);
        Response rebuffered = logger.logAndRebufferResponse("GenesysAuthClient#fetchToken", Logger.Level.FULL, original, 18L);

        String readBack = Util.toString(rebuffered.body().asReader(StandardCharsets.UTF_8));
        assertThat(readBack).isEqualTo(payload);
    }
}
