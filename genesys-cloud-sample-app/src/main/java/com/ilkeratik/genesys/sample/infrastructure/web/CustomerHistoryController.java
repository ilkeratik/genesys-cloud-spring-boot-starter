package com.ilkeratik.genesys.sample.infrastructure.web;

import com.ilkeratik.genesys.sample.application.CustomerHistoryUseCase;
import com.ilkeratik.genesys.sample.domain.model.CrmCustomer;
import com.ilkeratik.genesys.sample.domain.model.CrmNote;
import com.ilkeratik.genesys.sample.domain.model.CustomerInteractionHistory;
import com.ilkeratik.genesys.sample.domain.model.CustomerProfile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/v1/customers")
@Tag(
        name = "Customers & History",
        description = "External CRM profile and notes paired with Genesys Cloud externalTag interaction history"
)
public class CustomerHistoryController {

    private final CustomerHistoryUseCase customerHistoryUseCase;

    public CustomerHistoryController(CustomerHistoryUseCase customerHistoryUseCase) {
        this.customerHistoryUseCase = customerHistoryUseCase;
    }

    @GetMapping
    @Operation(summary = "Search customers in External CRM by name, CRM ID, organization, or account code")
    public List<CrmCustomer> listCustomers(@RequestParam(required = false) String q) {
        return customerHistoryUseCase.searchCustomers(q);
    }

    @GetMapping("/{crmId}")
    @Operation(summary = "Get customer profile and notes from External CRM")
    public CustomerProfile getCustomerProfile(@PathVariable @NotBlank String crmId) {
        return customerHistoryUseCase.getCustomerProfile(crmId);
    }

    @PostMapping("/{crmId}/notes")
    @Operation(summary = "Add a note to the customer record in External CRM")
    public ResponseEntity<CrmNote> addCustomerNote(
            @PathVariable @NotBlank String crmId,
            @Valid @RequestBody CreateCrmNoteRequest request
    ) {
        CrmNote created = customerHistoryUseCase.addCustomerNote(crmId, request.text(), request.author());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{crmId}/history")
    @Operation(summary = "Get enriched Genesys Cloud interaction history via externalTag (1–31 day window)")
    public CustomerInteractionHistory getCustomerHistory(
            @PathVariable @NotBlank String crmId,
            @RequestParam(defaultValue = "30") @Min(1) @Max(31) int days,
            @RequestParam(required = false) String mediaType,
            @RequestParam(required = false) String queueId
    ) {
        return customerHistoryUseCase.getCustomerHistory(crmId, days, mediaType, queueId);
    }
}
