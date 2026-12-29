package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysDivision(
        String id,
        String name,
        String description,
        Boolean homeDivision,
        String selfUri
) {}
