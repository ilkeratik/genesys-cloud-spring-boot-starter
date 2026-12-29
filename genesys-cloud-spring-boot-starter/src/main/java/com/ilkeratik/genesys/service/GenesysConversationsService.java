package com.ilkeratik.genesys.service;

import com.ilkeratik.genesys.client.GenesysConversationsClient;
import com.ilkeratik.genesys.model.ExternalTagRequest;
import com.ilkeratik.genesys.model.GenesysConversation;
import com.ilkeratik.genesys.model.GenesysConversationSummaries;
import com.ilkeratik.genesys.model.GenesysRecording;
import com.ilkeratik.genesys.model.ParticipantAttributesRequest;
import java.util.List;
import java.util.Map;

public class GenesysConversationsService {

    private final GenesysConversationsClient conversationsClient;
    private final GenesysResilientExecutor executor;

    public GenesysConversationsService(
            GenesysConversationsClient conversationsClient,
            GenesysResilientExecutor executor
    ) {
        this.conversationsClient = conversationsClient;
        this.executor = executor;
    }

    public GenesysConversation getConversation(String conversationId) {
        return executor.executeRead(() -> conversationsClient.getConversation(conversationId));
    }

    public List<GenesysRecording> getRecordings(String conversationId) {
        return executor.executeRead(() -> conversationsClient.getRecordings(conversationId));
    }

    public GenesysConversationSummaries getSummaries(String conversationId) {
        return executor.executeRead(() -> conversationsClient.getSummaries(conversationId));
    }

    /**
     * Uses {@link GenesysResilientExecutor#executeWrite} so HTTP 5xx/timeouts are never blindly retried.
     */
    public Map<String, Object> updateParticipantAttributes(
            String conversationId,
            String participantId,
            ParticipantAttributesRequest request
    ) {
        return executor.executeWrite(
                () -> conversationsClient.updateParticipantAttributes(conversationId, participantId, request));
    }

    /**
     * Sets the conversation-level {@code externalTag} (e.g. an opaque External CRM ID) so EU orgs
     * can correlate Genesys interactions without storing PII inside Genesys Cloud.
     */
    public Map<String, Object> updateExternalTag(String conversationId, ExternalTagRequest request) {
        return executor.executeWrite(() -> conversationsClient.updateExternalTag(conversationId, request));
    }
}
