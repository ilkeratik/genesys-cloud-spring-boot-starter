package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysPage<T>(
        List<T> entities,
        Integer pageSize,
        Integer pageNumber,
        Long total,
        Integer pageCount,
        String nextUri,
        String previousUri
) {}
