package com.ilkeratik.genesys.sample.domain.port;

import java.util.Map;

/**
 * Outbound port for resolving queue, wrap-up code, and agent display names.
 */
public interface RoutingDirectoryPort {

    Map<String, String> queueNamesById();

    Map<String, String> wrapupNamesById();

    String resolveAgentName(String userId, String fallbackName);
}
