package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysEstimatedWaitTime(
        Long estimatedWaitTimeSeconds,
        String mediaType
) {}
