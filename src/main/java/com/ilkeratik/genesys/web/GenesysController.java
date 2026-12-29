package com.ilkeratik.genesys.web;

import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse;
import com.ilkeratik.genesys.model.GenesysDivision;
import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.model.GenesysQueue;
import com.ilkeratik.genesys.model.GenesysUser;
import com.ilkeratik.genesys.model.GenesysUserPresence;
import com.ilkeratik.genesys.service.GenesysDirectoryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/genesys")
public class GenesysController {

    private final GenesysDirectoryService directoryService;

    public GenesysController(GenesysDirectoryService directoryService) {
        this.directoryService = directoryService;
    }

    @GetMapping("/users")
    public GenesysPage<GenesysUser> listUsers(
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) String state
    ) {
        return directoryService.listUsers(pageNumber, pageSize, state);
    }

    @GetMapping("/users/{userId}")
    public GenesysUser getUser(@PathVariable @NotBlank String userId) {
        return directoryService.getUser(userId);
    }

    @GetMapping("/users/{userId}/presence")
    public GenesysUserPresence getUserPresence(@PathVariable @NotBlank String userId) {
        return directoryService.getUserPresence(userId);
    }

    @GetMapping("/queues")
    public GenesysPage<GenesysQueue> listQueues(
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) String name
    ) {
        return directoryService.listQueues(pageNumber, pageSize, name);
    }

    @GetMapping("/queues/{queueId}")
    public GenesysQueue getQueue(@PathVariable @NotBlank String queueId) {
        return directoryService.getQueue(queueId);
    }

    @GetMapping("/divisions")
    public GenesysPage<GenesysDivision> listDivisions(
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize
    ) {
        return directoryService.listDivisions(pageNumber, pageSize);
    }

    @PostMapping("/conversations/query")
    public ConversationDetailsQueryResponse queryConversations(
            @Valid @RequestBody ConversationDetailsQueryRequest request
    ) {
        return directoryService.queryConversations(request);
    }

    @DeleteMapping("/cache")
    public ResponseEntity<Void> evictCaches() {
        directoryService.evictAllCaches();
        return ResponseEntity.noContent().build();
    }
}
