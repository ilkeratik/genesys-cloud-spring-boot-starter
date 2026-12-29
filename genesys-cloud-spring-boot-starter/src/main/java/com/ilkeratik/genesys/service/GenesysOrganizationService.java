package com.ilkeratik.genesys.service;

import com.ilkeratik.genesys.client.GenesysOrganizationClient;
import com.ilkeratik.genesys.config.GenesysProperties;
import com.ilkeratik.genesys.model.GenesysDivision;
import com.ilkeratik.genesys.model.GenesysOrganization;
import com.ilkeratik.genesys.model.GenesysPage;
import java.util.List;

/**
 * Uncached resilient gateway for Genesys Cloud Organization &amp; Divisions APIs.
 * Caching policy belongs in the consuming application layer.
 */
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

    public GenesysOrganization getOrganization() {
        return executor.executeRead(organizationClient::getOrganization);
    }

    public GenesysPage<GenesysDivision> listDivisions(int pageNumber, int pageSize) {
        return executor.executeRead(() -> organizationClient.listDivisions(pageNumber, pageSize));
    }

    public List<GenesysDivision> listAllDivisions() {
        return GenesysPagination.fetchAll(
                page -> executor.executeRead(() -> organizationClient.listDivisions(page, pagination.defaultPageSize())),
                pagination.maxPages()
        );
    }

    public GenesysDivision getDivision(String divisionId) {
        return executor.executeRead(() -> organizationClient.getDivision(divisionId));
    }
}
