package com.ilkeratik.genesys.sample.web;

import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.model.GenesysQueue;
import com.ilkeratik.genesys.model.GenesysRoutingSkill;
import com.ilkeratik.genesys.model.GenesysRoutingStatus;
import com.ilkeratik.genesys.model.GenesysUser;
import com.ilkeratik.genesys.model.GenesysUserPresence;
import com.ilkeratik.genesys.model.GenesysUserSearchRequest;
import com.ilkeratik.genesys.model.GenesysUserSearchResponse;
import com.ilkeratik.genesys.service.GenesysUsersService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/genesys/users")
public class GenesysUsersController {

    private final GenesysUsersService usersService;

    public GenesysUsersController(GenesysUsersService usersService) {
        this.usersService = usersService;
    }

    @GetMapping
    public GenesysPage<GenesysUser> listUsers(
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String expand
    ) {
        return usersService.listUsers(pageNumber, pageSize, state, expand);
    }

    @GetMapping("/{userId}")
    public GenesysUser getUser(
            @PathVariable @NotBlank String userId,
            @RequestParam(required = false) String expand
    ) {
        return usersService.getUser(userId, expand);
    }

    @PostMapping("/search")
    public GenesysUserSearchResponse searchUsers(@Valid @RequestBody GenesysUserSearchRequest request) {
        return usersService.searchUsers(request);
    }

    @GetMapping("/{userId}/presence")
    public GenesysUserPresence getUserPresence(@PathVariable @NotBlank String userId) {
        return usersService.getUserPresence(userId);
    }

    @GetMapping("/{userId}/routing-status")
    public GenesysRoutingStatus getUserRoutingStatus(@PathVariable @NotBlank String userId) {
        return usersService.getUserRoutingStatus(userId);
    }

    @GetMapping("/{userId}/queues")
    public GenesysPage<GenesysQueue> getUserQueues(
            @PathVariable @NotBlank String userId,
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize
    ) {
        return usersService.getUserQueues(userId, pageNumber, pageSize);
    }

    @GetMapping("/{userId}/skills")
    public GenesysPage<GenesysRoutingSkill> getUserSkills(
            @PathVariable @NotBlank String userId,
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize
    ) {
        return usersService.getUserSkills(userId, pageNumber, pageSize);
    }
}
