package com.ilkeratik.genesys.service;

import com.ilkeratik.genesys.cache.GenesysCacheNames;
import com.ilkeratik.genesys.client.GenesysAnalyticsClient;
import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse;
import com.ilkeratik.genesys.model.QueueObservationQueryRequest;
import com.ilkeratik.genesys.model.QueueObservationQueryResponse;
import org.springframework.cache.annotation.Cacheable;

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

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.LIVE_METRICS,
            key = "'obs:' + #request.hashCode()",
            sync = true
    )
    public QueueObservationQueryResponse queryQueueObservations(QueueObservationQueryRequest request) {
        return executor.executeRead(() -> analyticsClient.queryQueueObservations(request));
    }
}
