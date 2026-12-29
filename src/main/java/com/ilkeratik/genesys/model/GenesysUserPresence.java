package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysUserPresence(
        String id,
        String source,
        PresenceDefinition presenceDefinition,
        String message,
        String modifiedDate
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PresenceDefinition(
            String id,
            String systemPresence,
            String selfUri
    ) {}
}
