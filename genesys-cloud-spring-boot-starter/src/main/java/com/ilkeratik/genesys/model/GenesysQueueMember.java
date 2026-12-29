package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysQueueMember(
        String id,
        String name,
        Boolean joined,
        Integer ringNumber,
        GenesysUser user
) {}
