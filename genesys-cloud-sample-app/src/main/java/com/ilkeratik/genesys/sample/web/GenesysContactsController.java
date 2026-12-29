package com.ilkeratik.genesys.sample.web;

import com.ilkeratik.genesys.model.GenesysExternalContact;
import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.sample.service.ContactHistoryService;
import com.ilkeratik.genesys.sample.service.ContactHistoryService.ContactHistoryResponse;
import com.ilkeratik.genesys.sample.service.ContactHistoryService.ContactProfileResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/genesys/contacts")
@Tag(name = "Contacts & History", description = "External Contacts 360° profiles, notes, and enriched 31-day interaction history")
public class GenesysContactsController {

    private final ContactHistoryService contactHistoryService;

    public GenesysContactsController(ContactHistoryService contactHistoryService) {
        this.contactHistoryService = contactHistoryService;
    }

    @GetMapping
    @Operation(summary = "Search or list External Contacts (cached 2m)")
    public GenesysPage<GenesysExternalContact> listContacts(
            @RequestParam(defaultValue = "1") @Min(1) int pageNumber,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) String q
    ) {
        return contactHistoryService.searchContacts(pageNumber, pageSize, q);
    }

    @GetMapping("/{contactId}")
    @Operation(summary = "Get External Contact profile and CRM notes")
    public ContactProfileResponse getContactProfile(@PathVariable @NotBlank String contactId) {
        return contactHistoryService.getContactProfile(contactId);
    }

    @GetMapping("/{contactId}/history")
    @Operation(summary = "Get enriched contact interaction history (1–31 day window)")
    public ContactHistoryResponse getContactHistory(
            @PathVariable @NotBlank String contactId,
            @RequestParam(defaultValue = "30") @Min(1) @Max(31) int days,
            @RequestParam(required = false) String mediaType,
            @RequestParam(required = false) String queueId
    ) {
        return contactHistoryService.getContactHistory(contactId, days, mediaType, queueId);
    }
}
