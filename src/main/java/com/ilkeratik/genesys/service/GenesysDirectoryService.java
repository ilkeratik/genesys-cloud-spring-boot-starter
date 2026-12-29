package com.ilkeratik.genesys.service;

import com.ilkeratik.genesys.client.GenesysPlatformClient;
import com.ilkeratik.genesys.config.CacheConfig;
import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse;
import com.ilkeratik.genesys.model.GenesysDivision;
import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.model.GenesysQueue;
import com.ilkeratik.genesys.model.GenesysUser;
import com.ilkeratik.genesys.model.GenesysUserPresence;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;

@Service
public class GenesysDirectoryService {

    private static final Logger log = LoggerFactory.getLogger(GenesysDirectoryService.class);

    private final GenesysPlatformClient platformClient;
    private final GenesysResilientExecutor executor;

    public GenesysDirectoryService(GenesysPlatformClient platformClient, GenesysResilientExecutor executor) {
        this.platformClient = platformClient;
        this.executor = executor;
    }

    @Cacheable(
            cacheNames = CacheConfig.USERS_CACHE,
            key = "'page:' + #pageNumber + ':' + #pageSize + ':' + (#state == null ? 'all' : #state)",
            unless = "#result == null"
    )
    public GenesysPage<GenesysUser> listUsers(int pageNumber, int pageSize, String state) {
        return executor.execute(() -> platformClient.listUsers(pageNumber, pageSize, state));
    }

    @Cacheable(
            cacheNames = CacheConfig.USERS_CACHE,
            key = "'id:' + #userId",
            unless = "#result == null"
    )
    public GenesysUser getUser(String userId) {
        return executor.execute(() -> platformClient.getUser(userId));
    }

    @Cacheable(
            cacheNames = CacheConfig.USER_PRESENCE_CACHE,
            key = "#userId",
            unless = "#result == null"
    )
    public GenesysUserPresence getUserPresence(String userId) {
        return executor.execute(() -> platformClient.getUserPresence(userId));
    }

    @Cacheable(
            cacheNames = CacheConfig.QUEUES_CACHE,
            key = "'page:' + #pageNumber + ':' + #pageSize + ':' + (#name == null ? 'all' : #name)",
            unless = "#result == null"
    )
    public GenesysPage<GenesysQueue> listQueues(int pageNumber, int pageSize, String name) {
        return executor.execute(() -> platformClient.listQueues(pageNumber, pageSize, name));
    }

    @Cacheable(
            cacheNames = CacheConfig.QUEUES_CACHE,
            key = "'id:' + #queueId",
            unless = "#result == null"
    )
    public GenesysQueue getQueue(String queueId) {
        return executor.execute(() -> platformClient.getQueue(queueId));
    }

    @Cacheable(
            cacheNames = CacheConfig.DIVISIONS_CACHE,
            key = "'page:' + #pageNumber + ':' + #pageSize",
            unless = "#result == null"
    )
    public GenesysPage<GenesysDivision> listDivisions(int pageNumber, int pageSize) {
        return executor.execute(() -> platformClient.listDivisions(pageNumber, pageSize));
    }

    public ConversationDetailsQueryResponse queryConversations(ConversationDetailsQueryRequest request) {
        return executor.execute(() -> platformClient.queryConversationDetails(request));
    }

    @Caching(evict = {
            @CacheEvict(cacheNames = CacheConfig.USERS_CACHE, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.QUEUES_CACHE, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.DIVISIONS_CACHE, allEntries = true),
            @CacheEvict(cacheNames = CacheConfig.USER_PRESENCE_CACHE, allEntries = true)
    })
    public void evictAllCaches() {
        log.info("Evicted all Genesys Cloud directory and presence caches");
    }
}
