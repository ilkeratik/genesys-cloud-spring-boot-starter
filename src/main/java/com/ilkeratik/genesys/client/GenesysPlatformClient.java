package com.ilkeratik.genesys.client;

import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse;
import com.ilkeratik.genesys.model.GenesysDivision;
import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.model.GenesysQueue;
import com.ilkeratik.genesys.model.GenesysUser;
import com.ilkeratik.genesys.model.GenesysUserPresence;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(
        name = "genesys-platform",
        url = "${genesys.api-base-url:https://api.${genesys.region:mypurecloud.ie}}",
        configuration = GenesysPlatformFeignConfig.class
)
public interface GenesysPlatformClient {

    @GetMapping(value = "/api/v2/users", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysPage<GenesysUser> listUsers(
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("pageSize") int pageSize,
            @RequestParam(value = "state", required = false) String state
    );

    @GetMapping(value = "/api/v2/users/{userId}", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysUser getUser(@PathVariable("userId") String userId);

    @GetMapping(value = "/api/v2/users/{userId}/presences/purecloud", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysUserPresence getUserPresence(@PathVariable("userId") String userId);

    @GetMapping(value = "/api/v2/routing/queues", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysPage<GenesysQueue> listQueues(
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("pageSize") int pageSize,
            @RequestParam(value = "name", required = false) String name
    );

    @GetMapping(value = "/api/v2/routing/queues/{queueId}", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysQueue getQueue(@PathVariable("queueId") String queueId);

    @GetMapping(value = "/api/v2/authorization/divisions", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysPage<GenesysDivision> listDivisions(
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("pageSize") int pageSize
    );

    @PostMapping(
            value = "/api/v2/analytics/conversations/details/query",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    ConversationDetailsQueryResponse queryConversationDetails(@RequestBody ConversationDetailsQueryRequest request);
}
