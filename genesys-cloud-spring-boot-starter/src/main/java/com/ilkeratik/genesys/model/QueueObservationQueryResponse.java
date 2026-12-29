package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record QueueObservationQueryResponse(
        List<ObservationResult> results
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ObservationResult(
            Map<String, String> group,
            List<ObservationData> data
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ObservationData(
            String metric,
            String qualifier,
            Map<String, Object> stats
    ) {}
}
