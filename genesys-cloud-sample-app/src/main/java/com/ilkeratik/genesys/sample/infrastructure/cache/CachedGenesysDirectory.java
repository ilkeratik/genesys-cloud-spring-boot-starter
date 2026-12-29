package com.ilkeratik.genesys.sample.infrastructure.cache;

import com.ilkeratik.genesys.model.GenesysDataTable;
import com.ilkeratik.genesys.model.GenesysDivision;
import com.ilkeratik.genesys.model.GenesysEstimatedWaitTime;
import com.ilkeratik.genesys.model.GenesysOrganization;
import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.model.GenesysQueue;
import com.ilkeratik.genesys.model.GenesysQueueMember;
import com.ilkeratik.genesys.model.GenesysRoutingSkill;
import com.ilkeratik.genesys.model.GenesysRoutingStatus;
import com.ilkeratik.genesys.model.GenesysUser;
import com.ilkeratik.genesys.model.GenesysUserPresence;
import com.ilkeratik.genesys.model.GenesysWrapupCode;
import com.ilkeratik.genesys.model.QueueObservationQueryRequest;
import com.ilkeratik.genesys.model.QueueObservationQueryResponse;
import com.ilkeratik.genesys.service.GenesysAnalyticsService;
import com.ilkeratik.genesys.service.GenesysArchitectService;
import com.ilkeratik.genesys.service.GenesysOrganizationService;
import com.ilkeratik.genesys.service.GenesysRoutingService;
import com.ilkeratik.genesys.service.GenesysUsersService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

/**
 * Application-layer caching decorator wrapping the uncached starter gateways.
 * Freshness TTLs are owned here by the consuming bounded context.
 */
@Component
public class CachedGenesysDirectory {

    private final GenesysOrganizationService organizationService;
    private final GenesysRoutingService routingService;
    private final GenesysUsersService usersService;
    private final GenesysAnalyticsService analyticsService;
    private final GenesysArchitectService architectService;

    public CachedGenesysDirectory(
            GenesysOrganizationService organizationService,
            GenesysRoutingService routingService,
            GenesysUsersService usersService,
            GenesysAnalyticsService analyticsService,
            GenesysArchitectService architectService
    ) {
        this.organizationService = organizationService;
        this.routingService = routingService;
        this.usersService = usersService;
        this.analyticsService = analyticsService;
        this.architectService = architectService;
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.ORGANIZATION, key = "'me'", sync = true)
    public GenesysOrganization getOrganization() {
        return organizationService.getOrganization();
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.DIVISIONS,
            key = "'page:' + #pageNumber + ':' + #pageSize", sync = true)
    public GenesysPage<GenesysDivision> listDivisions(int pageNumber, int pageSize) {
        return organizationService.listDivisions(pageNumber, pageSize);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.DIVISIONS,
            key = "'id:' + #divisionId", sync = true)
    public GenesysDivision getDivision(String divisionId) {
        return organizationService.getDivision(divisionId);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.QUEUES,
            key = "'page:' + #pageNumber + ':' + #pageSize + ':' + (#name == null ? 'all' : #name) + ':' + (#divisionId == null ? 'all' : #divisionId)",
            sync = true)
    public GenesysPage<GenesysQueue> listQueues(int pageNumber, int pageSize, String name, String divisionId) {
        return routingService.listQueues(pageNumber, pageSize, name, divisionId);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.QUEUES, key = "'all'", sync = true)
    public List<GenesysQueue> listAllQueues() {
        return routingService.listAllQueues();
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.QUEUES, key = "'id:' + #queueId", sync = true)
    public GenesysQueue getQueue(String queueId) {
        return routingService.getQueue(queueId);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.QUEUES,
            key = "'name:' + #name.toLowerCase()", sync = true)
    public Optional<GenesysQueue> getQueueByName(String name) {
        return routingService.getQueueByName(name);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.QUEUE_MEMBERS,
            key = "'members:' + #queueId + ':' + #pageNumber + ':' + #pageSize + ':' + (#joined == null ? 'all' : #joined)",
            sync = true)
    public GenesysPage<GenesysQueueMember> listQueueMembers(String queueId, int pageNumber, int pageSize, Boolean joined) {
        return routingService.listQueueMembers(queueId, pageNumber, pageSize, joined);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.QUEUES,
            key = "'wrapup:' + #queueId + ':' + #pageNumber + ':' + #pageSize", sync = true)
    public GenesysPage<GenesysWrapupCode> listQueueWrapupCodes(String queueId, int pageNumber, int pageSize) {
        return routingService.listQueueWrapupCodes(queueId, pageNumber, pageSize);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.LIVE_METRICS,
            key = "'ewt:' + #queueId + ':' + (#mediaType == null ? 'all' : #mediaType)", sync = true)
    public GenesysEstimatedWaitTime getEstimatedWaitTime(String queueId, String mediaType) {
        return routingService.getEstimatedWaitTime(queueId, mediaType);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.ROUTING_METADATA,
            key = "'skills:' + #pageNumber + ':' + #pageSize + ':' + (#name == null ? 'all' : #name)", sync = true)
    public GenesysPage<GenesysRoutingSkill> listSkills(int pageNumber, int pageSize, String name) {
        return routingService.listSkills(pageNumber, pageSize, name);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.ROUTING_METADATA,
            key = "'wrapups:' + #pageNumber + ':' + #pageSize + ':' + (#name == null ? 'all' : #name)", sync = true)
    public GenesysPage<GenesysWrapupCode> listWrapupCodes(int pageNumber, int pageSize, String name) {
        return routingService.listWrapupCodes(pageNumber, pageSize, name);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.USERS,
            key = "'page:' + #pageNumber + ':' + #pageSize + ':' + (#state == null ? 'all' : #state) + ':' + (#expand == null ? 'none' : #expand)",
            sync = true)
    public GenesysPage<GenesysUser> listUsers(int pageNumber, int pageSize, String state, String expand) {
        return usersService.listUsers(pageNumber, pageSize, state, expand);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.USERS,
            key = "'id:' + #userId + ':' + (#expand == null ? 'none' : #expand)", sync = true)
    public GenesysUser getUser(String userId, String expand) {
        return usersService.getUser(userId, expand);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.USER_PRESENCE,
            key = "'presence:' + #userId", sync = true)
    public GenesysUserPresence getUserPresence(String userId) {
        return usersService.getUserPresence(userId);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.USER_PRESENCE,
            key = "'routing:' + #userId", sync = true)
    public GenesysRoutingStatus getUserRoutingStatus(String userId) {
        return usersService.getUserRoutingStatus(userId);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.USERS,
            key = "'queues:' + #userId + ':' + #pageNumber + ':' + #pageSize", sync = true)
    public GenesysPage<GenesysQueue> getUserQueues(String userId, int pageNumber, int pageSize) {
        return usersService.getUserQueues(userId, pageNumber, pageSize);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.USERS,
            key = "'skills:' + #userId + ':' + #pageNumber + ':' + #pageSize", sync = true)
    public GenesysPage<GenesysRoutingSkill> getUserSkills(String userId, int pageNumber, int pageSize) {
        return usersService.getUserSkills(userId, pageNumber, pageSize);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.LIVE_METRICS,
            key = "'obs:' + #request.hashCode()", sync = true)
    public QueueObservationQueryResponse queryQueueObservations(QueueObservationQueryRequest request) {
        return analyticsService.queryQueueObservations(request);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.DATATABLES,
            key = "'tables:' + #pageNumber + ':' + #pageSize + ':' + (#name == null ? 'all' : #name)", sync = true)
    public GenesysPage<GenesysDataTable> listDataTables(int pageNumber, int pageSize, String name) {
        return architectService.listDataTables(pageNumber, pageSize, name);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.DATATABLES,
            key = "'rows:' + #datatableId + ':' + #pageNumber + ':' + #pageSize + ':' + (#showBrief == null ? 'false' : #showBrief)",
            sync = true)
    public GenesysPage<Map<String, Object>> listDataTableRows(
            String datatableId,
            int pageNumber,
            int pageSize,
            Boolean showBrief
    ) {
        return architectService.listDataTableRows(datatableId, pageNumber, pageSize, showBrief);
    }

    @Cacheable(cacheManager = AppCacheNames.CACHE_MANAGER, cacheNames = AppCacheNames.DATATABLES,
            key = "'row:' + #datatableId + ':' + #rowId + ':' + (#showBrief == null ? 'false' : #showBrief)",
            sync = true)
    public Map<String, Object> getDataTableRow(String datatableId, String rowId, Boolean showBrief) {
        return architectService.getDataTableRow(datatableId, rowId, showBrief);
    }
}
