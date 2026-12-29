package com.ilkeratik.genesys.auth;

import com.ilkeratik.genesys.logging.GenesysCorrelation;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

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

        String correlationId = MDC.get(GenesysCorrelation.MDC_KEY);
        if (correlationId != null && !correlationId.isBlank()) {
            template.header(GenesysCorrelation.HEADER, correlationId);
        }
    }
}
