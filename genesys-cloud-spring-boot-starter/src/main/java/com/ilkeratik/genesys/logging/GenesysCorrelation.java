package com.ilkeratik.genesys.logging;

/**
 * Web-free correlation ID constants shared across MDC propagation and outgoing Feign requests.
 */
public final class GenesysCorrelation {

    public static final String HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    private GenesysCorrelation() {}
}
