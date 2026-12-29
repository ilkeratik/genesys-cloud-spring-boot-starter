package com.ilkeratik.genesys.auth;

import com.ilkeratik.genesys.logging.CorrelationAndAuditFilter;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/**
 * Instantiated inside {@code GenesysPlatformFeignConfig} only (not a global Spring bean)
 * so bearer tokens are never accidentally attached to unrelated Feign clients.
 */
public class GenesysAuthRequestInterceptor implements RequestInterceptor {

    private final GenesysTokenService tokenService;

    public GenesysAuthRequestInterceptor(GenesysTokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    public void apply(RequestTemplate template) {
        String token = tokenService.getAccessToken();
        template.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        template.header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);

        String correlationId = MDC.get(CorrelationAndAuditFilter.CORRELATION_ID_MDC_KEY);
        if (correlationId != null && !correlationId.isBlank()) {
            template.header(CorrelationAndAuditFilter.CORRELATION_ID_HEADER, correlationId);
        }
    }
}
