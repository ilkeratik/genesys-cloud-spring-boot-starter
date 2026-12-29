package com.ilkeratik.genesys.service;

import com.ilkeratik.genesys.client.GenesysUsersClient;
import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.model.GenesysQueue;
import com.ilkeratik.genesys.model.GenesysRoutingSkill;
import com.ilkeratik.genesys.model.GenesysRoutingStatus;
import com.ilkeratik.genesys.model.GenesysUser;
import com.ilkeratik.genesys.model.GenesysUserPresence;
import com.ilkeratik.genesys.model.GenesysUserSearchRequest;
import com.ilkeratik.genesys.model.GenesysUserSearchResponse;

/**
 * Uncached resilient gateway for Genesys Cloud Users APIs.
 * Caching policy belongs in the consuming application layer.
 */
public class GenesysUsersService {

    private final GenesysUsersClient usersClient;
    private final GenesysResilientExecutor executor;

    public GenesysUsersService(GenesysUsersClient usersClient, GenesysResilientExecutor executor) {
        this.usersClient = usersClient;
        this.executor = executor;
    }

    public GenesysPage<GenesysUser> listUsers(int pageNumber, int pageSize, String state, String expand) {
        return executor.executeRead(() -> usersClient.listUsers(pageNumber, pageSize, state, expand));
    }

    public GenesysUser getUser(String userId, String expand) {
        return executor.executeRead(() -> usersClient.getUser(userId, expand));
    }

    public GenesysUserSearchResponse searchUsers(GenesysUserSearchRequest request) {
        return executor.executeRead(() -> usersClient.searchUsers(request));
    }

    public GenesysUserPresence getUserPresence(String userId) {
        return executor.executeRead(() -> usersClient.getUserPresence(userId));
    }

    public GenesysRoutingStatus getUserRoutingStatus(String userId) {
        return executor.executeRead(() -> usersClient.getUserRoutingStatus(userId));
    }

    public GenesysPage<GenesysQueue> getUserQueues(String userId, int pageNumber, int pageSize) {
        return executor.executeRead(() -> usersClient.getUserQueues(userId, pageNumber, pageSize));
    }

    public GenesysPage<GenesysRoutingSkill> getUserSkills(String userId, int pageNumber, int pageSize) {
        return executor.executeRead(() -> usersClient.getUserSkills(userId, pageNumber, pageSize));
    }
}
