package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysQueue(
        String id,
        String name,
        String description,
        Integer memberCount,
        GenesysDivision division,
        String selfUri
) {}
