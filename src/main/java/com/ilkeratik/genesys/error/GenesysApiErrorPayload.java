package com.ilkeratik.genesys.error;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysApiErrorPayload(
        Integer status,
        String code,
        String message,
        String contextId,
        String entityId,
        String entityName,
        List<Detail> details,
        List<NestedError> errors
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Detail(String errorCode, String fieldName) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record NestedError(Integer status, String code, String message) {}
}
