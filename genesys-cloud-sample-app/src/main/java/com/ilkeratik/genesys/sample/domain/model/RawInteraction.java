package com.ilkeratik.genesys.sample.domain.model;

/**
 * Transport-agnostic interaction snapshot returned by {@link com.ilkeratik.genesys.sample.domain.port.InteractionHistoryPort}
 * so the domain and application layers never depend on Genesys Cloud DTOs.
 */
public record RawInteraction(
        String conversationId,
        String externalTag,
        String startTime,
        String endTime,
        String mediaType,
        String direction,
        String ani,
        String dnis,
        String queueId,
        String agentId,
        String agentFallbackName,
        String wrapUpCode,
        String wrapUpNote,
        String disconnectType,
        Long handleTimeMs,
        Long talkTimeMs,
        Long acwTimeMs,
        Long waitTimeMs,
        Long ivrTimeMs,
        Long heldTimeMs
) {}
