package com.ilkeratik.genesys.client;

import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.model.GenesysQueue;
import com.ilkeratik.genesys.model.GenesysRoutingSkill;
import com.ilkeratik.genesys.model.GenesysRoutingStatus;
import com.ilkeratik.genesys.model.GenesysUser;
import com.ilkeratik.genesys.model.GenesysUserPresence;
import com.ilkeratik.genesys.model.GenesysUserSearchRequest;
import com.ilkeratik.genesys.model.GenesysUserSearchResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(
        name = "genesys-platform",
        contextId = "genesysUsersClient",
        url = "${genesys.api-base-url:https://api.${genesys.region:mypurecloud.ie}}",
        configuration = GenesysPlatformFeignConfig.class
)
public interface GenesysUsersClient {

    @GetMapping(value = "/api/v2/users", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysPage<GenesysUser> listUsers(
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("pageSize") int pageSize,
            @RequestParam(value = "state", required = false) String state,
            @RequestParam(value = "expand", required = false) String expand
    );

    @GetMapping(value = "/api/v2/users/{userId}", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysUser getUser(
            @PathVariable("userId") String userId,
            @RequestParam(value = "expand", required = false) String expand
    );

    @PostMapping(
            value = "/api/v2/users/search",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    GenesysUserSearchResponse searchUsers(@RequestBody GenesysUserSearchRequest request);

    @GetMapping(value = "/api/v2/users/{userId}/presences/purecloud", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysUserPresence getUserPresence(@PathVariable("userId") String userId);

    @GetMapping(value = "/api/v2/users/{userId}/routingstatus", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysRoutingStatus getUserRoutingStatus(@PathVariable("userId") String userId);

    @GetMapping(value = "/api/v2/users/{userId}/queues", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysPage<GenesysQueue> getUserQueues(
            @PathVariable("userId") String userId,
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("pageSize") int pageSize
    );

    @GetMapping(value = "/api/v2/users/{userId}/routingskills", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysPage<GenesysRoutingSkill> getUserSkills(
            @PathVariable("userId") String userId,
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("pageSize") int pageSize
    );
}
