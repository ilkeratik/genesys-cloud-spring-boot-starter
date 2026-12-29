package com.ilkeratik.genesys.service;

import com.ilkeratik.genesys.client.GenesysAnalyticsClient;
import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse;
import com.ilkeratik.genesys.model.QueueObservationQueryRequest;
import com.ilkeratik.genesys.model.QueueObservationQueryResponse;

/**
 * Uncached resilient gateway for Genesys Cloud Analytics APIs.
 * Caching policy belongs in the consuming application layer.
 */
public class GenesysAnalyticsService {

    private final GenesysAnalyticsClient analyticsClient;
    private final GenesysResilientExecutor executor;

    public GenesysAnalyticsService(GenesysAnalyticsClient analyticsClient, GenesysResilientExecutor executor) {
        this.analyticsClient = analyticsClient;
        this.executor = executor;
    }

    public ConversationDetailsQueryResponse queryConversationDetails(ConversationDetailsQueryRequest request) {
        return executor.executeRead(() -> analyticsClient.queryConversationDetails(request));
    }

    public QueueObservationQueryResponse queryQueueObservations(QueueObservationQueryRequest request) {
        return executor.executeRead(() -> analyticsClient.queryQueueObservations(request));
    }
}
