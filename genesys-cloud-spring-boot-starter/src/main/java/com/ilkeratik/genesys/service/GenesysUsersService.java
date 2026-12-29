package com.ilkeratik.genesys.service;

import com.ilkeratik.genesys.cache.GenesysCacheNames;
import com.ilkeratik.genesys.client.GenesysUsersClient;
import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.model.GenesysQueue;
import com.ilkeratik.genesys.model.GenesysRoutingSkill;
import com.ilkeratik.genesys.model.GenesysRoutingStatus;
import com.ilkeratik.genesys.model.GenesysUser;
import com.ilkeratik.genesys.model.GenesysUserPresence;
import com.ilkeratik.genesys.model.GenesysUserSearchRequest;
import com.ilkeratik.genesys.model.GenesysUserSearchResponse;
import org.springframework.cache.annotation.Cacheable;

public class GenesysUsersService {

    private final GenesysUsersClient usersClient;
    private final GenesysResilientExecutor executor;

    public GenesysUsersService(GenesysUsersClient usersClient, GenesysResilientExecutor executor) {
        this.usersClient = usersClient;
        this.executor = executor;
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.USERS,
            key = "'page:' + #pageNumber + ':' + #pageSize + ':' + (#state == null ? 'all' : #state) + ':' + (#expand == null ? 'none' : #expand)",
            sync = true
    )
    public GenesysPage<GenesysUser> listUsers(int pageNumber, int pageSize, String state, String expand) {
        return executor.executeRead(() -> usersClient.listUsers(pageNumber, pageSize, state, expand));
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.USERS,
            key = "'id:' + #userId + ':' + (#expand == null ? 'none' : #expand)",
            sync = true
    )
    public GenesysUser getUser(String userId, String expand) {
        return executor.executeRead(() -> usersClient.getUser(userId, expand));
    }

    public GenesysUserSearchResponse searchUsers(GenesysUserSearchRequest request) {
        return executor.executeRead(() -> usersClient.searchUsers(request));
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.USER_PRESENCE,
            key = "'presence:' + #userId",
            sync = true
    )
    public GenesysUserPresence getUserPresence(String userId) {
        return executor.executeRead(() -> usersClient.getUserPresence(userId));
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.USER_PRESENCE,
            key = "'routing:' + #userId",
            sync = true
    )
    public GenesysRoutingStatus getUserRoutingStatus(String userId) {
        return executor.executeRead(() -> usersClient.getUserRoutingStatus(userId));
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.USERS,
            key = "'queues:' + #userId + ':' + #pageNumber + ':' + #pageSize",
            sync = true
    )
    public GenesysPage<GenesysQueue> getUserQueues(String userId, int pageNumber, int pageSize) {
        return executor.executeRead(() -> usersClient.getUserQueues(userId, pageNumber, pageSize));
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.USERS,
            key = "'skills:' + #userId + ':' + #pageNumber + ':' + #pageSize",
            sync = true
    )
    public GenesysPage<GenesysRoutingSkill> getUserSkills(String userId, int pageNumber, int pageSize) {
        return executor.executeRead(() -> usersClient.getUserSkills(userId, pageNumber, pageSize));
    }
}
