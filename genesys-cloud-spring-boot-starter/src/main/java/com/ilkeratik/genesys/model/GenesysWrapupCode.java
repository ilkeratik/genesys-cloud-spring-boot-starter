package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysWrapupCode(
        String id,
        String name,
        GenesysDivision division,
        String selfUri
) {}
