package com.ilkeratik.genesys.sample.infrastructure.web;

import com.ilkeratik.genesys.logging.GenesysCorrelation;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Inbound HTTP filter owned by the web application (not the non-web starter library).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationAndAuditFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(CorrelationAndAuditFilter.class);

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        long startNanos = System.nanoTime();
        String incoming = request.getHeader(GenesysCorrelation.HEADER);
        String correlationId = (incoming != null && !incoming.isBlank()) ? incoming.trim() : UUID.randomUUID().toString();

        MDC.put(GenesysCorrelation.MDC_KEY, correlationId);
        response.setHeader(GenesysCorrelation.HEADER, correlationId);

        try {
            filterChain.doFilter(request, response);
        } finally {
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            if (!request.getRequestURI().startsWith("/actuator")) {
                log.info("HTTP {} {} -> status={} elapsedMs={}",
                        request.getMethod(), request.getRequestURI(), response.getStatus(), elapsedMs);
            }
            MDC.remove(GenesysCorrelation.MDC_KEY);
        }
    }
}
