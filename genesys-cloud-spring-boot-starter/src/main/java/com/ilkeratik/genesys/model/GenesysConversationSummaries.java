package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/**
 * Response model for {@code GET /api/v2/conversations/{conversationId}/summaries}
 * (Genesys Cloud Agent Copilot / Virtual Agent conversation summaries).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysConversationSummaries(
        List<SessionSummary> sessionSummaries
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SessionSummary(
            String id,
            String text,
            Double confidence,
            String status,
            String mediaType,
            String communicationId,
            String dateCreated,
            String dateModified,
            EditedSummary editedSummary,
            PredictedText predictedReason,
            PredictedText predictedResolution,
            List<PredictedWrapupCode> predictedWrapupCodes
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record EditedSummary(
            String id,
            String text,
            String dateModified
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PredictedText(
            String text,
            Double confidence
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PredictedWrapupCode(
            String id,
            String name,
            Double confidence
    ) {
    }
}
