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
            String externalTag,
            List<String> divisionIds,
            List<ParticipantDetail> participants
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ParticipantDetail(
            String participantId,
            String participantName,
            String purpose,
            String userId,
            String externalContactId,
            List<SessionDetail> sessions
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SessionDetail(
            String sessionId,
            String mediaType,
            String direction,
            String ani,
            String dnis,
            String provider,
            List<SegmentDetail> segments,
            List<MetricDetail> metrics
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SegmentDetail(
            String segmentType,
            String segmentStart,
            String segmentEnd,
            String queueId,
            String wrapUpCode,
            String wrapUpNote,
            String disconnectType
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MetricDetail(String name, Long value) {}
}
