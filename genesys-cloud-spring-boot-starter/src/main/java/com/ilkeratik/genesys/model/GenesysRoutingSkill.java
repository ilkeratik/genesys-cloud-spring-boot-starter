package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysRoutingSkill(
        String id,
        String name,
        String state,
        String selfUri
) {}
