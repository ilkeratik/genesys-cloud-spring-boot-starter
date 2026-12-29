package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysContactNote(
        String id,
        String entityId,
        String entityType,
        String noteText,
        String modifyDate,
        String createDate,
        UserRef createdBy
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record UserRef(String id, String name) {}
}
