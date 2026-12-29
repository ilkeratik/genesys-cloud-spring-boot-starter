package com.ilkeratik.genesys.sample.web;

import com.ilkeratik.genesys.model.GenesysEstimatedWaitTime;
import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.model.GenesysQueue;
import com.ilkeratik.genesys.model.GenesysQueueMember;
import com.ilkeratik.genesys.model.GenesysRoutingSkill;
import com.ilkeratik.genesys.model.GenesysWrapupCode;
import com.ilkeratik.genesys.service.GenesysRoutingService;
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
public class GenesysRoutingController {

    private final GenesysRoutingService routingService;

    public GenesysRoutingController(GenesysRoutingService routingService) {
        this.routingService = routingService;
    }

    @GetMapping("/queues")
    public GenesysPage<GenesysQueue> listQueues(
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String divisionId
    ) {
        return routingService.listQueues(pageNumber, pageSize, name, divisionId);
    }

    @GetMapping("/queues/all")
    public List<GenesysQueue> listAllQueues() {
        return routingService.listAllQueues();
    }

    @GetMapping("/queues/by-name")
    public ResponseEntity<GenesysQueue> getQueueByName(@RequestParam @NotBlank String name) {
        return routingService.getQueueByName(name)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/queues/{queueId}")
    public GenesysQueue getQueue(@PathVariable @NotBlank String queueId) {
        return routingService.getQueue(queueId);
    }

    @GetMapping("/queues/{queueId}/members")
    public GenesysPage<GenesysQueueMember> listQueueMembers(
            @PathVariable @NotBlank String queueId,
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) Boolean joined
    ) {
        return routingService.listQueueMembers(queueId, pageNumber, pageSize, joined);
    }

    @GetMapping("/queues/{queueId}/wrapup-codes")
    public GenesysPage<GenesysWrapupCode> listQueueWrapupCodes(
            @PathVariable @NotBlank String queueId,
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize
    ) {
        return routingService.listQueueWrapupCodes(queueId, pageNumber, pageSize);
    }

    @GetMapping("/queues/{queueId}/ewt")
    public GenesysEstimatedWaitTime getEstimatedWaitTime(
            @PathVariable @NotBlank String queueId,
            @RequestParam(required = false) String mediaType
    ) {
        return routingService.getEstimatedWaitTime(queueId, mediaType);
    }

    @GetMapping("/skills")
    public GenesysPage<GenesysRoutingSkill> listSkills(
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) String name
    ) {
        return routingService.listSkills(pageNumber, pageSize, name);
    }

    @GetMapping("/wrapup-codes")
    public GenesysPage<GenesysWrapupCode> listWrapupCodes(
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) String name
    ) {
        return routingService.listWrapupCodes(pageNumber, pageSize, name);
    }
}
