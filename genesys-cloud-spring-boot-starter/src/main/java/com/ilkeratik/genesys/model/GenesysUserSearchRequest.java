package com.ilkeratik.genesys.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;

public record GenesysUserSearchRequest(
        @Min(1) Integer pageNumber,
        @Min(1) @Max(100) Integer pageSize,
        String sortOrder,
        String sortBy,
        @Valid List<SearchCriteria> query
) {
    public GenesysUserSearchRequest {
        pageNumber = pageNumber == null ? 1 : pageNumber;
        pageSize = pageSize == null ? 25 : pageSize;
        sortOrder = (sortOrder == null || sortOrder.isBlank()) ? "ASC" : sortOrder;
    }

    public record SearchCriteria(
            String type,
            List<String> fields,
            String value,
            List<String> values,
            String operator
    ) {}
}
