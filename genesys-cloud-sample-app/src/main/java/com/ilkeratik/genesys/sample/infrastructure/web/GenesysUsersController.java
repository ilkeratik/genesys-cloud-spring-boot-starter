package com.ilkeratik.genesys.sample.infrastructure.web;

import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.model.GenesysQueue;
import com.ilkeratik.genesys.model.GenesysRoutingSkill;
import com.ilkeratik.genesys.model.GenesysRoutingStatus;
import com.ilkeratik.genesys.model.GenesysUser;
import com.ilkeratik.genesys.model.GenesysUserPresence;
import com.ilkeratik.genesys.model.GenesysUserSearchRequest;
import com.ilkeratik.genesys.model.GenesysUserSearchResponse;
import com.ilkeratik.genesys.sample.infrastructure.cache.CachedGenesysDirectory;
import com.ilkeratik.genesys.service.GenesysUsersService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Users & Agents", description = "Users, search, presence, ACD routing status, queues, and skills (app-cached reads)")
public class GenesysUsersController {

    private final CachedGenesysDirectory directory;
    private final GenesysUsersService usersService;

    public GenesysUsersController(CachedGenesysDirectory directory, GenesysUsersService usersService) {
        this.directory = directory;
        this.usersService = usersService;
    }

    @GetMapping
    @Operation(summary = "List users (app-cached 2m)")
    public GenesysPage<GenesysUser> listUsers(
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String expand
    ) {
        return directory.listUsers(pageNumber, pageSize, state, expand);
    }

    @GetMapping("/{userId}")
    @Operation(summary = "Get user by ID (app-cached 2m)")
    public GenesysUser getUser(
            @PathVariable @NotBlank String userId,
            @RequestParam(required = false) String expand
    ) {
        return directory.getUser(userId, expand);
    }

    @PostMapping("/search")
    @Operation(summary = "Search users (uncached)")
    public GenesysUserSearchResponse searchUsers(@Valid @RequestBody GenesysUserSearchRequest request) {
        return usersService.searchUsers(request);
    }

    @GetMapping("/{userId}/presence")
    @Operation(summary = "Get user presence (app-cached 15s)")
    public GenesysUserPresence getUserPresence(@PathVariable @NotBlank String userId) {
        return directory.getUserPresence(userId);
    }

    @GetMapping("/{userId}/routing-status")
    @Operation(summary = "Get user ACD routing status (app-cached 15s)")
    public GenesysRoutingStatus getUserRoutingStatus(@PathVariable @NotBlank String userId) {
        return directory.getUserRoutingStatus(userId);
    }

    @GetMapping("/{userId}/queues")
    @Operation(summary = "List queues assigned to a user (app-cached 2m)")
    public GenesysPage<GenesysQueue> getUserQueues(
            @PathVariable @NotBlank String userId,
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize
    ) {
        return directory.getUserQueues(userId, pageNumber, pageSize);
    }

    @GetMapping("/{userId}/skills")
    @Operation(summary = "List routing skills assigned to a user (app-cached 2m)")
    public GenesysPage<GenesysRoutingSkill> getUserSkills(
            @PathVariable @NotBlank String userId,
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize
    ) {
        return directory.getUserSkills(userId, pageNumber, pageSize);
    }
}
