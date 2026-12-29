package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysDataTable(
        String id,
        String name,
        String description,
        GenesysDivision division,
        String selfUri
) {}
