package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysRoutingStatus(
        String userId,
        String status,
        String startTime
) {}
