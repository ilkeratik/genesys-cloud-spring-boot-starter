package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysUser(
        String id,
        String name,
        String email,
        String username,
        String department,
        String title,
        String state,
        GenesysDivision division,
        String selfUri
) {}
