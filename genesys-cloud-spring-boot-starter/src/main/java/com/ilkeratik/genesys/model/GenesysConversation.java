package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysConversation(
        String id,
        String startTime,
        String endTime,
        String address,
        String externalTag,
        List<Participant> participants
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Participant(
            String id,
            String name,
            String purpose,
            String queueId,
            String userId,
            Map<String, String> attributes
    ) {}
}
