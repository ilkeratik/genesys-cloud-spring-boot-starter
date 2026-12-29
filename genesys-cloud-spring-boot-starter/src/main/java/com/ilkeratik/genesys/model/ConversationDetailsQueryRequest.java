package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ConversationDetailsQueryRequest(
        @NotBlank(message = "interval is required (ISO-8601 range, e.g. 2026-12-01T00:00:00Z/2026-12-02T00:00:00Z)")
        String interval,
        @Valid PagingSpec paging,
        String order,
        String orderBy,
        @Valid List<ConversationFilter> conversationFilters,
        @Valid List<SegmentFilter> segmentFilters
) {
    public ConversationDetailsQueryRequest(String interval, PagingSpec paging, String order, String orderBy) {
        this(interval, paging, order, orderBy, List.of(), List.of());
    }

    public ConversationDetailsQueryRequest(
            String interval,
            PagingSpec paging,
            String order,
            String orderBy,
            List<SegmentFilter> segmentFilters
    ) {
        this(interval, paging, order, orderBy, List.of(), segmentFilters);
    }

    public ConversationDetailsQueryRequest {
        paging = paging == null ? new PagingSpec(25, 1) : paging;
        order = (order == null || order.isBlank()) ? "desc" : order;
        orderBy = (orderBy == null || orderBy.isBlank()) ? "conversationStart" : orderBy;
        conversationFilters = conversationFilters == null ? List.of() : List.copyOf(conversationFilters);
        segmentFilters = segmentFilters == null ? List.of() : List.copyOf(segmentFilters);
    }

    public record PagingSpec(@Min(1) @Max(100) int pageSize, @Min(1) int pageNumber) {}

    public record ConversationFilter(String type, @Valid List<Predicate> predicates) {}

    public record SegmentFilter(String type, @Valid List<Predicate> predicates) {}

    public record Predicate(String type, String dimension, String operator, String value) {
        public static Predicate dimension(String dimension, String operator, String value) {
            return new Predicate("dimension", dimension, operator, value);
        }
    }

    public static Builder builder(String interval) {
        return new Builder(interval);
    }

    public static final class Builder {
        private final String interval;
        private PagingSpec paging = new PagingSpec(25, 1);
        private String order = "desc";
        private String orderBy = "conversationStart";
        private final java.util.List<Predicate> conversationPredicates = new java.util.ArrayList<>();
        private final java.util.List<Predicate> segmentPredicates = new java.util.ArrayList<>();

        private Builder(String interval) {
            this.interval = interval;
        }

        public Builder externalTag(String tag) {
            if (tag != null && !tag.isBlank()) {
                conversationPredicates.add(Predicate.dimension("externalTag", "matches", tag.trim()));
            }
            return this;
        }

        public Builder mediaType(String mediaType) {
            if (mediaType != null && !mediaType.isBlank()) {
                segmentPredicates.add(Predicate.dimension("mediaType", "matches", mediaType.trim().toLowerCase(java.util.Locale.ROOT)));
            }
            return this;
        }

        public Builder queueId(String queueId) {
            if (queueId != null && !queueId.isBlank()) {
                segmentPredicates.add(Predicate.dimension("queueId", "matches", queueId.trim()));
            }
            return this;
        }

        public Builder conversationPredicate(String dimension, String operator, String value) {
            if (value != null && !value.isBlank()) {
                conversationPredicates.add(Predicate.dimension(dimension, operator, value.trim()));
            }
            return this;
        }

        public Builder segmentPredicate(String dimension, String operator, String value) {
            if (value != null && !value.isBlank()) {
                segmentPredicates.add(Predicate.dimension(dimension, operator, value.trim()));
            }
            return this;
        }

        public Builder page(int pageNumber, int pageSize) {
            this.paging = new PagingSpec(pageSize, pageNumber);
            return this;
        }

        public Builder order(String order, String orderBy) {
            this.order = order;
            this.orderBy = orderBy;
            return this;
        }

        public ConversationDetailsQueryRequest build() {
            List<ConversationFilter> convFilters = conversationPredicates.isEmpty()
                    ? List.of()
                    : List.of(new ConversationFilter("and", List.copyOf(conversationPredicates)));
            List<SegmentFilter> segFilters = segmentPredicates.isEmpty()
                    ? List.of()
                    : List.of(new SegmentFilter("and", List.copyOf(segmentPredicates)));
            return new ConversationDetailsQueryRequest(interval, paging, order, orderBy, convFilters, segFilters);
        }
    }
}
