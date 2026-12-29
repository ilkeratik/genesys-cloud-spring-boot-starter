package com.ilkeratik.genesys.service;

import com.ilkeratik.genesys.client.GenesysRoutingClient;
import com.ilkeratik.genesys.config.GenesysProperties;
import com.ilkeratik.genesys.model.GenesysEstimatedWaitTime;
import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.model.GenesysQueue;
import com.ilkeratik.genesys.model.GenesysQueueMember;
import com.ilkeratik.genesys.model.GenesysRoutingSkill;
import com.ilkeratik.genesys.model.GenesysWrapupCode;
import java.util.List;
import java.util.Optional;

/**
 * Uncached resilient gateway for Genesys Cloud Routing APIs.
 * Caching policy belongs in the consuming application layer.
 */
public class GenesysRoutingService {

    private final GenesysRoutingClient routingClient;
    private final GenesysResilientExecutor executor;
    private final GenesysProperties.Pagination pagination;

    public GenesysRoutingService(
            GenesysRoutingClient routingClient,
            GenesysResilientExecutor executor,
            GenesysProperties properties
    ) {
        this.routingClient = routingClient;
        this.executor = executor;
        this.pagination = properties.pagination();
    }

    public GenesysPage<GenesysQueue> listQueues(int pageNumber, int pageSize, String name, String divisionId) {
        return executor.executeRead(() -> routingClient.listQueues(pageNumber, pageSize, name, divisionId));
    }

    public List<GenesysQueue> listAllQueues() {
        return GenesysPagination.fetchAll(
                page -> executor.executeRead(() -> routingClient.listQueues(page, pagination.defaultPageSize(), null, null)),
                pagination.maxPages()
        );
    }

    public GenesysQueue getQueue(String queueId) {
        return executor.executeRead(() -> routingClient.getQueue(queueId));
    }

    public Optional<GenesysQueue> getQueueByName(String name) {
        GenesysPage<GenesysQueue> page = executor.executeRead(() -> routingClient.listQueues(1, 25, name, null));
        if (page == null || page.entities() == null) {
            return Optional.empty();
        }
        return page.entities().stream()
                .filter(q -> q.name() != null && q.name().equalsIgnoreCase(name))
                .findFirst();
    }

    public GenesysPage<GenesysQueueMember> listQueueMembers(String queueId, int pageNumber, int pageSize, Boolean joined) {
        return executor.executeRead(() -> routingClient.listQueueMembers(queueId, pageNumber, pageSize, joined));
    }

    public GenesysPage<GenesysWrapupCode> listQueueWrapupCodes(String queueId, int pageNumber, int pageSize) {
        return executor.executeRead(() -> routingClient.listQueueWrapupCodes(queueId, pageNumber, pageSize));
    }

    public GenesysEstimatedWaitTime getEstimatedWaitTime(String queueId, String mediaType) {
        return executor.executeRead(() -> routingClient.getEstimatedWaitTime(queueId, mediaType));
    }

    public GenesysPage<GenesysRoutingSkill> listSkills(int pageNumber, int pageSize, String name) {
        return executor.executeRead(() -> routingClient.listSkills(pageNumber, pageSize, name));
    }

    public GenesysPage<GenesysWrapupCode> listWrapupCodes(int pageNumber, int pageSize, String name) {
        return executor.executeRead(() -> routingClient.listWrapupCodes(pageNumber, pageSize, name));
    }
}
