package com.ilkeratik.genesys.sample.domain.model;

import java.util.List;
import java.util.Map;

public record CustomerInteractionHistory(
        String crmId,
        String interval,
        int windowDays,
        int totalInteractions,
        Long avgHandleTimeMs,
        String lastInteractionAt,
        Map<String, Long> channelBreakdown,
        List<EnrichedInteraction> interactions
) {}
