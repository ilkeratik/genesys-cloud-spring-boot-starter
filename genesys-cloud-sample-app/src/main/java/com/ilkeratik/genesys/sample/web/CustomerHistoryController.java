package com.ilkeratik.genesys.sample.web;

import com.ilkeratik.genesys.sample.crm.CrmCustomer;
import com.ilkeratik.genesys.sample.service.ContactHistoryService;
import com.ilkeratik.genesys.sample.service.ContactHistoryService.ContactHistoryResponse;
import com.ilkeratik.genesys.sample.service.ContactHistoryService.CustomerProfileResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/customers")
@Tag(
        name = "Customers & History",
        description = "External CRM profile/notes paired with Genesys Cloud externalTag interaction history (EU zero-PII-in-Genesys pattern)"
)
public class CustomerHistoryController {

    private final ContactHistoryService contactHistoryService;

    public CustomerHistoryController(ContactHistoryService contactHistoryService) {
        this.contactHistoryService = contactHistoryService;
    }

    @GetMapping
    @Operation(summary = "Search customers in External CRM by name, CRM ID, organization, or account code")
    public List<CrmCustomer> listCustomers(@RequestParam(required = false) String q) {
        return contactHistoryService.searchCustomers(q);
    }

    @GetMapping("/{crmId}")
    @Operation(summary = "Get customer profile and notes from External CRM")
    public CustomerProfileResponse getCustomerProfile(@PathVariable @NotBlank String crmId) {
        return contactHistoryService.getCustomerProfile(crmId);
    }

    @GetMapping("/{crmId}/history")
    @Operation(summary = "Get enriched Genesys Cloud interaction history via externalTag (1–31 day window)")
    public ContactHistoryResponse getCustomerHistory(
            @PathVariable @NotBlank String crmId,
            @RequestParam(defaultValue = "30") @Min(1) @Max(31) int days,
            @RequestParam(required = false) String mediaType,
            @RequestParam(required = false) String queueId
    ) {
        return contactHistoryService.getCustomerHistory(crmId, days, mediaType, queueId);
    }
}
