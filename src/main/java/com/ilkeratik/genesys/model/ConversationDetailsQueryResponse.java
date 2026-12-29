package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ConversationDetailsQueryResponse(
        List<ConversationSummary> conversations,
        Long totalHits
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ConversationSummary(
            String conversationId,
            String conversationStart,
            String conversationEnd,
            String originatingDirection,
            List<String> divisionIds
    ) {}
}
