package com.ilkeratik.genesys.client;

import com.ilkeratik.genesys.model.GenesysEstimatedWaitTime;
import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.model.GenesysQueue;
import com.ilkeratik.genesys.model.GenesysQueueMember;
import com.ilkeratik.genesys.model.GenesysRoutingSkill;
import com.ilkeratik.genesys.model.GenesysWrapupCode;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(
        name = "genesys-platform",
        contextId = "genesysRoutingClient",
        url = "${genesys.api-base-url:https://api.${genesys.region:mypurecloud.ie}}",
        configuration = GenesysPlatformFeignConfig.class
)
public interface GenesysRoutingClient {

    @GetMapping(value = "/api/v2/routing/queues", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysPage<GenesysQueue> listQueues(
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("pageSize") int pageSize,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "divisionId", required = false) String divisionId
    );

    @GetMapping(value = "/api/v2/routing/queues/{queueId}", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysQueue getQueue(@PathVariable("queueId") String queueId);

    @GetMapping(value = "/api/v2/routing/queues/{queueId}/members", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysPage<GenesysQueueMember> listQueueMembers(
            @PathVariable("queueId") String queueId,
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("pageSize") int pageSize,
            @RequestParam(value = "joined", required = false) Boolean joined
    );

    @GetMapping(value = "/api/v2/routing/queues/{queueId}/wrapupcodes", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysPage<GenesysWrapupCode> listQueueWrapupCodes(
            @PathVariable("queueId") String queueId,
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("pageSize") int pageSize
    );

    @GetMapping(value = "/api/v2/routing/queues/{queueId}/estimatedwaittime", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysEstimatedWaitTime getEstimatedWaitTime(
            @PathVariable("queueId") String queueId,
            @RequestParam(value = "mediaType", required = false) String mediaType
    );

    @GetMapping(value = "/api/v2/routing/skills", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysPage<GenesysRoutingSkill> listSkills(
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("pageSize") int pageSize,
            @RequestParam(value = "name", required = false) String name
    );

    @GetMapping(value = "/api/v2/routing/wrapupcodes", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysPage<GenesysWrapupCode> listWrapupCodes(
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("pageSize") int pageSize,
            @RequestParam(value = "name", required = false) String name
    );
}
