package com.ilkeratik.genesys.sample.infrastructure.web;

import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse;
import com.ilkeratik.genesys.model.ExternalTagRequest;
import com.ilkeratik.genesys.model.GenesysConversation;
import com.ilkeratik.genesys.model.GenesysConversationSummaries;
import com.ilkeratik.genesys.model.GenesysDataTable;
import com.ilkeratik.genesys.model.GenesysDivision;
import com.ilkeratik.genesys.model.GenesysOrganization;
import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.model.GenesysRecording;
import com.ilkeratik.genesys.model.ParticipantAttributesRequest;
import com.ilkeratik.genesys.model.QueueObservationQueryRequest;
import com.ilkeratik.genesys.model.QueueObservationQueryResponse;
import com.ilkeratik.genesys.sample.infrastructure.cache.CacheAdminService;
import com.ilkeratik.genesys.sample.infrastructure.cache.CacheStatsSnapshot;
import com.ilkeratik.genesys.sample.infrastructure.cache.CachedGenesysDirectory;
import com.ilkeratik.genesys.service.GenesysAnalyticsService;
import com.ilkeratik.genesys.service.GenesysConversationsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/genesys")
@Tag(name = "Operations, Analytics & Cache", description = "Organization, conversations, recordings, analytics, Architect Data Tables, and app cache admin")
public class GenesysOperationsController {

    private final CachedGenesysDirectory directory;
    private final GenesysAnalyticsService analyticsService;
    private final GenesysConversationsService conversationsService;
    private final CacheAdminService cacheAdminService;

    public GenesysOperationsController(
            CachedGenesysDirectory directory,
            GenesysAnalyticsService analyticsService,
            GenesysConversationsService conversationsService,
            CacheAdminService cacheAdminService
    ) {
        this.directory = directory;
        this.analyticsService = analyticsService;
        this.conversationsService = conversationsService;
        this.cacheAdminService = cacheAdminService;
    }

    @GetMapping("/organization")
    @Operation(summary = "Get organization metadata (app-cached 30m)")
    public GenesysOrganization getOrganization() {
        return directory.getOrganization();
    }

    @GetMapping("/divisions")
    @Operation(summary = "List divisions (app-cached 15m)")
    public GenesysPage<GenesysDivision> listDivisions(
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize
    ) {
        return directory.listDivisions(pageNumber, pageSize);
    }

    @GetMapping("/divisions/{divisionId}")
    @Operation(summary = "Get division by ID (app-cached 15m)")
    public GenesysDivision getDivision(@PathVariable @NotBlank String divisionId) {
        return directory.getDivision(divisionId);
    }

    @GetMapping("/conversations/{conversationId}")
    @Operation(summary = "Get conversation detail and participant attributes")
    public GenesysConversation getConversation(@PathVariable @NotBlank String conversationId) {
        return conversationsService.getConversation(conversationId);
    }

    @GetMapping("/conversations/{conversationId}/recordings")
    @Operation(summary = "List recording metadata for a conversation")
    public List<GenesysRecording> getConversationRecordings(@PathVariable @NotBlank String conversationId) {
        return conversationsService.getRecordings(conversationId);
    }

    @GetMapping("/conversations/{conversationId}/summaries")
    @Operation(summary = "Get Agent Copilot / Virtual Agent conversation summaries")
    public GenesysConversationSummaries getConversationSummaries(
            @PathVariable @NotBlank String conversationId
    ) {
        return conversationsService.getSummaries(conversationId);
    }

    @PatchMapping("/conversations/{conversationId}/participants/{participantId}/attributes")
    @Operation(summary = "Update participant attributes (write-safe: retries 429 only)")
    public Map<String, Object> updateParticipantAttributes(
            @PathVariable @NotBlank String conversationId,
            @PathVariable @NotBlank String participantId,
            @Valid @RequestBody ParticipantAttributesRequest request
    ) {
        return conversationsService.updateParticipantAttributes(conversationId, participantId, request);
    }

    @PutMapping("/conversations/{conversationId}/tags")
    @Operation(summary = "Set conversation externalTag (e.g. opaque External CRM ID, write-safe: retries 429 only)")
    public Map<String, Object> updateExternalTag(
            @PathVariable @NotBlank String conversationId,
            @Valid @RequestBody ExternalTagRequest request
    ) {
        return conversationsService.updateExternalTag(conversationId, request);
    }

    @PostMapping("/analytics/conversations/query")
    @Operation(summary = "Query Analytics Conversation Details (uncached)")
    public ConversationDetailsQueryResponse queryConversationDetails(
            @Valid @RequestBody ConversationDetailsQueryRequest request
    ) {
        return analyticsService.queryConversationDetails(request);
    }

    @PostMapping("/analytics/queues/observations")
    @Operation(summary = "Query live queue observations (app-cached 10s)")
    public QueueObservationQueryResponse queryQueueObservations(
            @Valid @RequestBody QueueObservationQueryRequest request
    ) {
        return directory.queryQueueObservations(request);
    }

    @GetMapping("/datatables")
    @Operation(summary = "List Architect Data Tables (app-cached 5m)")
    public GenesysPage<GenesysDataTable> listDataTables(
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) String name
    ) {
        return directory.listDataTables(pageNumber, pageSize, name);
    }

    @GetMapping("/datatables/{datatableId}/rows")
    @Operation(summary = "List Architect Data Table rows (app-cached 5m)")
    public GenesysPage<Map<String, Object>> listDataTableRows(
            @PathVariable @NotBlank String datatableId,
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) Boolean showBrief
    ) {
        return directory.listDataTableRows(datatableId, pageNumber, pageSize, showBrief);
    }

    @GetMapping("/datatables/{datatableId}/rows/{rowId}")
    @Operation(summary = "Get Architect Data Table row (app-cached 5m)")
    public Map<String, Object> getDataTableRow(
            @PathVariable @NotBlank String datatableId,
            @PathVariable @NotBlank String rowId,
            @RequestParam(required = false) Boolean showBrief
    ) {
        return directory.getDataTableRow(datatableId, rowId, showBrief);
    }

    @GetMapping("/cache/stats")
    @Operation(summary = "Get live Caffeine cache statistics across all app cache regions")
    public List<CacheStatsSnapshot> getCacheStats() {
        return cacheAdminService.snapshotStats();
    }

    @DeleteMapping("/cache")
    @Operation(summary = "Evict all app cache regions")
    public ResponseEntity<Void> evictAllCaches() {
        cacheAdminService.evictAll();
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/cache/{cacheName}")
    @Operation(summary = "Evict a single app cache region")
    public ResponseEntity<Void> evictCache(@PathVariable @NotBlank String cacheName) {
        return cacheAdminService.evictCache(cacheName)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }
}
