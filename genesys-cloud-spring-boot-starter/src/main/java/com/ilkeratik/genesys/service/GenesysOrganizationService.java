package com.ilkeratik.genesys.service;

import com.ilkeratik.genesys.cache.GenesysCacheNames;
import com.ilkeratik.genesys.client.GenesysOrganizationClient;
import com.ilkeratik.genesys.config.GenesysProperties;
import com.ilkeratik.genesys.model.GenesysDivision;
import com.ilkeratik.genesys.model.GenesysOrganization;
import com.ilkeratik.genesys.model.GenesysPage;
import java.util.List;
import org.springframework.cache.annotation.Cacheable;

public class GenesysOrganizationService {

    private final GenesysOrganizationClient organizationClient;
    private final GenesysResilientExecutor executor;
    private final GenesysProperties.Pagination pagination;

    public GenesysOrganizationService(
            GenesysOrganizationClient organizationClient,
            GenesysResilientExecutor executor,
            GenesysProperties properties
    ) {
        this.organizationClient = organizationClient;
        this.executor = executor;
        this.pagination = properties.pagination();
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.ORGANIZATION,
            key = "'me'",
            sync = true
    )
    public GenesysOrganization getOrganization() {
        return executor.executeRead(organizationClient::getOrganization);
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.DIVISIONS,
            key = "'page:' + #pageNumber + ':' + #pageSize",
            sync = true
    )
    public GenesysPage<GenesysDivision> listDivisions(int pageNumber, int pageSize) {
        return executor.executeRead(() -> organizationClient.listDivisions(pageNumber, pageSize));
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.DIVISIONS,
            key = "'all'",
            sync = true
    )
    public List<GenesysDivision> listAllDivisions() {
        return GenesysPagination.fetchAll(
                page -> executor.executeRead(() -> organizationClient.listDivisions(page, pagination.defaultPageSize())),
                pagination.maxPages()
        );
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.DIVISIONS,
            key = "'id:' + #divisionId",
            sync = true
    )
    public GenesysDivision getDivision(String divisionId) {
        return executor.executeRead(() -> organizationClient.getDivision(divisionId));
    }
}
