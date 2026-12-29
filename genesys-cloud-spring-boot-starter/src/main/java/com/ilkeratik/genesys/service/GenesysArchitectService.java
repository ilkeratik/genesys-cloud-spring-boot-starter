package com.ilkeratik.genesys.service;

import com.ilkeratik.genesys.cache.GenesysCacheNames;
import com.ilkeratik.genesys.client.GenesysArchitectClient;
import com.ilkeratik.genesys.model.GenesysDataTable;
import com.ilkeratik.genesys.model.GenesysPage;
import java.util.Map;
import org.springframework.cache.annotation.Cacheable;

public class GenesysArchitectService {

    private final GenesysArchitectClient architectClient;
    private final GenesysResilientExecutor executor;

    public GenesysArchitectService(GenesysArchitectClient architectClient, GenesysResilientExecutor executor) {
        this.architectClient = architectClient;
        this.executor = executor;
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.DATATABLES,
            key = "'tables:' + #pageNumber + ':' + #pageSize + ':' + (#name == null ? 'all' : #name)",
            sync = true
    )
    public GenesysPage<GenesysDataTable> listDataTables(int pageNumber, int pageSize, String name) {
        return executor.executeRead(() -> architectClient.listDataTables(pageNumber, pageSize, name));
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.DATATABLES,
            key = "'rows:' + #datatableId + ':' + #pageNumber + ':' + #pageSize + ':' + (#showBrief == null ? 'false' : #showBrief)",
            sync = true
    )
    public GenesysPage<Map<String, Object>> listDataTableRows(
            String datatableId,
            int pageNumber,
            int pageSize,
            Boolean showBrief
    ) {
        return executor.executeRead(() -> architectClient.listDataTableRows(datatableId, pageNumber, pageSize, showBrief));
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.DATATABLES,
            key = "'row:' + #datatableId + ':' + #rowId + ':' + (#showBrief == null ? 'false' : #showBrief)",
            sync = true
    )
    public Map<String, Object> getDataTableRow(String datatableId, String rowId, Boolean showBrief) {
        return executor.executeRead(() -> architectClient.getDataTableRow(datatableId, rowId, showBrief));
    }
}
