package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysUserSearchResponse(
        Long total,
        Integer pageCount,
        Integer pageSize,
        Integer pageNumber,
        List<GenesysUser> results
) {}
