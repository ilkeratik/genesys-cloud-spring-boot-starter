package com.ilkeratik.genesys.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record QueueObservationQueryRequest(
        @NotNull @Valid Filter filter,
        @NotEmpty List<String> metrics
) {
    public static final List<String> DEFAULT_METRICS = List.of("oWaiting", "oInteracting", "oOnQueueUsers");

    public static QueueObservationQueryRequest forQueues(List<String> queueIds) {
        return forQueues(queueIds, DEFAULT_METRICS);
    }

    public static QueueObservationQueryRequest forQueues(List<String> queueIds, List<String> metrics) {
        List<Predicate> predicates = (queueIds == null ? List.<String>of() : queueIds).stream()
                .filter(id -> id != null && !id.isBlank())
                .map(id -> new Predicate("queueId", "matches", id.trim()))
                .toList();
        return new QueueObservationQueryRequest(
                new Filter("or", predicates),
                metrics == null || metrics.isEmpty() ? DEFAULT_METRICS : List.copyOf(metrics)
        );
    }

    public record Filter(String type, List<Predicate> predicates) {}

    public record Predicate(String dimension, String operator, String value) {}
}
