package com.ilkeratik.genesys.service;

import com.ilkeratik.genesys.cache.GenesysCacheNames;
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
import org.springframework.cache.annotation.Cacheable;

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

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.QUEUES,
            key = "'page:' + #pageNumber + ':' + #pageSize + ':' + (#name == null ? 'all' : #name) + ':' + (#divisionId == null ? 'all' : #divisionId)",
            sync = true
    )
    public GenesysPage<GenesysQueue> listQueues(int pageNumber, int pageSize, String name, String divisionId) {
        return executor.executeRead(() -> routingClient.listQueues(pageNumber, pageSize, name, divisionId));
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.QUEUES,
            key = "'all'",
            sync = true
    )
    public List<GenesysQueue> listAllQueues() {
        return GenesysPagination.fetchAll(
                page -> executor.executeRead(() -> routingClient.listQueues(page, pagination.defaultPageSize(), null, null)),
                pagination.maxPages()
        );
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.QUEUES,
            key = "'id:' + #queueId",
            sync = true
    )
    public GenesysQueue getQueue(String queueId) {
        return executor.executeRead(() -> routingClient.getQueue(queueId));
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.QUEUES,
            key = "'name:' + #name.toLowerCase()",
            sync = true
    )
    public Optional<GenesysQueue> getQueueByName(String name) {
        GenesysPage<GenesysQueue> page = executor.executeRead(() -> routingClient.listQueues(1, 25, name, null));
        if (page == null || page.entities() == null) {
            return Optional.empty();
        }
        return page.entities().stream()
                .filter(q -> q.name() != null && q.name().equalsIgnoreCase(name))
                .findFirst();
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.QUEUE_MEMBERS,
            key = "'members:' + #queueId + ':' + #pageNumber + ':' + #pageSize + ':' + (#joined == null ? 'all' : #joined)",
            sync = true
    )
    public GenesysPage<GenesysQueueMember> listQueueMembers(String queueId, int pageNumber, int pageSize, Boolean joined) {
        return executor.executeRead(() -> routingClient.listQueueMembers(queueId, pageNumber, pageSize, joined));
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.QUEUES,
            key = "'wrapup:' + #queueId + ':' + #pageNumber + ':' + #pageSize",
            sync = true
    )
    public GenesysPage<GenesysWrapupCode> listQueueWrapupCodes(String queueId, int pageNumber, int pageSize) {
        return executor.executeRead(() -> routingClient.listQueueWrapupCodes(queueId, pageNumber, pageSize));
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.LIVE_METRICS,
            key = "'ewt:' + #queueId + ':' + (#mediaType == null ? 'all' : #mediaType)",
            sync = true
    )
    public GenesysEstimatedWaitTime getEstimatedWaitTime(String queueId, String mediaType) {
        return executor.executeRead(() -> routingClient.getEstimatedWaitTime(queueId, mediaType));
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.ROUTING_METADATA,
            key = "'skills:' + #pageNumber + ':' + #pageSize + ':' + (#name == null ? 'all' : #name)",
            sync = true
    )
    public GenesysPage<GenesysRoutingSkill> listSkills(int pageNumber, int pageSize, String name) {
        return executor.executeRead(() -> routingClient.listSkills(pageNumber, pageSize, name));
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.ROUTING_METADATA,
            key = "'wrapups:' + #pageNumber + ':' + #pageSize + ':' + (#name == null ? 'all' : #name)",
            sync = true
    )
    public GenesysPage<GenesysWrapupCode> listWrapupCodes(int pageNumber, int pageSize, String name) {
        return executor.executeRead(() -> routingClient.listWrapupCodes(pageNumber, pageSize, name));
    }
}
