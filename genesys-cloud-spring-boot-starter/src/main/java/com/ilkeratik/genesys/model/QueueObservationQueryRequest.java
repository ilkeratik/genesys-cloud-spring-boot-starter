package com.ilkeratik.genesys.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record QueueObservationQueryRequest(
        @NotNull @Valid Filter filter,
        @NotEmpty List<String> metrics
) {
    public record Filter(String type, List<Predicate> predicates) {}

    public record Predicate(String dimension, String operator, String value) {}
}
