package com.ilkeratik.genesys.sample.domain.model;

public record EnrichedInteraction(
        String conversationId,
        String externalTag,
        String startTime,
        String endTime,
        String mediaType,
        String direction,
        String ani,
        String dnis,
        String queueId,
        String queueName,
        String agentId,
        String agentName,
        String wrapUpCode,
        String wrapUpName,
        String wrapUpNote,
        String disconnectType,
        Long handleTimeMs,
        Long talkTimeMs,
        Long acwTimeMs,
        Long waitTimeMs,
        Long ivrTimeMs,
        Long heldTimeMs
) {}
