package com.ilkeratik.genesys.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record ConversationDetailsQueryRequest(
        @NotBlank(message = "interval is required (ISO-8601 range, e.g. 2026-12-01T00:00:00Z/2026-12-02T00:00:00Z)")
        String interval,
        @Valid PagingSpec paging,
        String order,
        String orderBy
) {

    public ConversationDetailsQueryRequest {
        paging = paging == null ? new PagingSpec(25, 1) : paging;
        order = (order == null || order.isBlank()) ? "desc" : order;
        orderBy = (orderBy == null || orderBy.isBlank()) ? "conversationStart" : orderBy;
    }

    public record PagingSpec(
            @Min(1) @Max(100) int pageSize,
            @Min(1) int pageNumber
    ) {}
}
