package com.ilkeratik.genesys.client;

import com.ilkeratik.genesys.model.GenesysDataTable;
import com.ilkeratik.genesys.model.GenesysPage;
import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(
        name = "genesys-platform",
        contextId = "genesysArchitectClient",
        url = "${genesys.api-base-url:https://api.${genesys.region:mypurecloud.ie}}",
        configuration = GenesysPlatformFeignConfig.class
)
public interface GenesysArchitectClient {

    @GetMapping(value = "/api/v2/flows/datatables", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysPage<GenesysDataTable> listDataTables(
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("pageSize") int pageSize,
            @RequestParam(value = "name", required = false) String name
    );

    @GetMapping(value = "/api/v2/flows/datatables/{datatableId}/rows", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysPage<Map<String, Object>> listDataTableRows(
            @PathVariable("datatableId") String datatableId,
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("pageSize") int pageSize,
            @RequestParam(value = "showbrief", required = false) Boolean showBrief
    );

    @GetMapping(value = "/api/v2/flows/datatables/{datatableId}/rows/{rowId}", produces = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> getDataTableRow(
            @PathVariable("datatableId") String datatableId,
            @PathVariable("rowId") String rowId,
            @RequestParam(value = "showbrief", required = false) Boolean showBrief
    );
}
