package com.ilkeratik.genesys.client;

import com.ilkeratik.genesys.model.GenesysDivision;
import com.ilkeratik.genesys.model.GenesysOrganization;
import com.ilkeratik.genesys.model.GenesysPage;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(
        name = "genesys-platform",
        contextId = "genesysOrganizationClient",
        url = "${genesys.api-base-url:https://api.${genesys.region:mypurecloud.ie}}",
        configuration = GenesysPlatformFeignConfig.class
)
public interface GenesysOrganizationClient {

    @GetMapping(value = "/api/v2/organizations/me", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysOrganization getOrganization();

    @GetMapping(value = "/api/v2/authorization/divisions", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysPage<GenesysDivision> listDivisions(
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("pageSize") int pageSize
    );

    @GetMapping(value = "/api/v2/authorization/divisions/{divisionId}", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysDivision getDivision(@PathVariable("divisionId") String divisionId);
}
