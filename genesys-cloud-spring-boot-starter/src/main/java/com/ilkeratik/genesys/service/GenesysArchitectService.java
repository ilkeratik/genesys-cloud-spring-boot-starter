package com.ilkeratik.genesys.service;

import com.ilkeratik.genesys.client.GenesysArchitectClient;
import com.ilkeratik.genesys.model.GenesysDataTable;
import com.ilkeratik.genesys.model.GenesysPage;
import java.util.Map;

/**
 * Uncached resilient gateway for Genesys Cloud Architect Data Tables APIs.
 * Caching policy belongs in the consuming application layer.
 */
public class GenesysArchitectService {

    private final GenesysArchitectClient architectClient;
    private final GenesysResilientExecutor executor;

    public GenesysArchitectService(GenesysArchitectClient architectClient, GenesysResilientExecutor executor) {
        this.architectClient = architectClient;
        this.executor = executor;
    }

    public GenesysPage<GenesysDataTable> listDataTables(int pageNumber, int pageSize, String name) {
        return executor.executeRead(() -> architectClient.listDataTables(pageNumber, pageSize, name));
    }

    public GenesysPage<Map<String, Object>> listDataTableRows(
            String datatableId,
            int pageNumber,
            int pageSize,
            Boolean showBrief
    ) {
        return executor.executeRead(() -> architectClient.listDataTableRows(datatableId, pageNumber, pageSize, showBrief));
    }

    public Map<String, Object> getDataTableRow(String datatableId, String rowId, Boolean showBrief) {
        return executor.executeRead(() -> architectClient.getDataTableRow(datatableId, rowId, showBrief));
    }
}
