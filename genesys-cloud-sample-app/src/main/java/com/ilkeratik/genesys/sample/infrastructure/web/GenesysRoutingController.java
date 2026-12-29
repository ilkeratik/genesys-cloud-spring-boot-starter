package com.ilkeratik.genesys.sample.infrastructure.web;

import com.ilkeratik.genesys.model.GenesysEstimatedWaitTime;
import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.model.GenesysQueue;
import com.ilkeratik.genesys.model.GenesysQueueMember;
import com.ilkeratik.genesys.model.GenesysRoutingSkill;
import com.ilkeratik.genesys.model.GenesysWrapupCode;
import com.ilkeratik.genesys.sample.infrastructure.cache.CachedGenesysDirectory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/genesys")
@Tag(name = "Routing & Queues", description = "Queues, members, wrap-up codes, skills, and estimated wait time (app-cached)")
public class GenesysRoutingController {

    private final CachedGenesysDirectory directory;

    public GenesysRoutingController(CachedGenesysDirectory directory) {
        this.directory = directory;
    }

    @GetMapping("/queues")
    @Operation(summary = "List queues (app-cached 5m)")
    public GenesysPage<GenesysQueue> listQueues(
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String divisionId
    ) {
        return directory.listQueues(pageNumber, pageSize, name, divisionId);
    }

    @GetMapping("/queues/all")
    @Operation(summary = "Auto-paginate and cache all queues (5m)")
    public List<GenesysQueue> listAllQueues() {
        return directory.listAllQueues();
    }

    @GetMapping("/queues/by-name")
    @Operation(summary = "Find a queue by exact name (app-cached 5m)")
    public ResponseEntity<GenesysQueue> getQueueByName(@RequestParam @NotBlank String name) {
        return directory.getQueueByName(name)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/queues/{queueId}")
    @Operation(summary = "Get queue by ID (app-cached 5m)")
    public GenesysQueue getQueue(@PathVariable @NotBlank String queueId) {
        return directory.getQueue(queueId);
    }

    @GetMapping("/queues/{queueId}/members")
    @Operation(summary = "List queue members (app-cached 1m)")
    public GenesysPage<GenesysQueueMember> listQueueMembers(
            @PathVariable @NotBlank String queueId,
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) Boolean joined
    ) {
        return directory.listQueueMembers(queueId, pageNumber, pageSize, joined);
    }

    @GetMapping("/queues/{queueId}/wrapup-codes")
    @Operation(summary = "List wrap-up codes for a queue (app-cached 5m)")
    public GenesysPage<GenesysWrapupCode> listQueueWrapupCodes(
            @PathVariable @NotBlank String queueId,
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize
    ) {
        return directory.listQueueWrapupCodes(queueId, pageNumber, pageSize);
    }

    @GetMapping("/queues/{queueId}/ewt")
    @Operation(summary = "Get queue estimated wait time (app-cached 10s)")
    public GenesysEstimatedWaitTime getEstimatedWaitTime(
            @PathVariable @NotBlank String queueId,
            @RequestParam(required = false) String mediaType
    ) {
        return directory.getEstimatedWaitTime(queueId, mediaType);
    }

    @GetMapping("/skills")
    @Operation(summary = "List routing skills (app-cached 10m)")
    public GenesysPage<GenesysRoutingSkill> listSkills(
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) String name
    ) {
        return directory.listSkills(pageNumber, pageSize, name);
    }

    @GetMapping("/wrapup-codes")
    @Operation(summary = "List wrap-up codes (app-cached 10m)")
    public GenesysPage<GenesysWrapupCode> listWrapupCodes(
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) String name
    ) {
        return directory.listWrapupCodes(pageNumber, pageSize, name);
    }
}
