package com.ilkeratik.genesys.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ilkeratik.genesys.config.GenesysProperties;
import com.ilkeratik.genesys.service.GenesysInterval;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class GenesysQueryBuildersTest {

    @Test
    void conversationBuilderPlacesExternalTagInConversationFiltersAndSegmentDimensionsSeparately() {
        ConversationDetailsQueryRequest req = ConversationDetailsQueryRequest.builder("2026-12-01T00:00:00Z/2026-12-29T00:00:00Z")
                .externalTag(" CRM-10482 ")
                .mediaType(" VOICE ")
                .queueId("   ")
                .queueId("q-2002")
                .page(2, 50)
                .order("asc", "conversationEnd")
                .build();

        assertThat(req.paging().pageNumber()).isEqualTo(2);
        assertThat(req.paging().pageSize()).isEqualTo(50);
        assertThat(req.order()).isEqualTo("asc");
        assertThat(req.orderBy()).isEqualTo("conversationEnd");

        assertThat(req.conversationFilters()).hasSize(1);
        assertThat(req.conversationFilters().getFirst().predicates())
                .extracting(ConversationDetailsQueryRequest.Predicate::dimension, ConversationDetailsQueryRequest.Predicate::value)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("externalTag", "CRM-10482"));

        assertThat(req.segmentFilters()).hasSize(1);
        assertThat(req.segmentFilters().getFirst().predicates())
                .extracting(ConversationDetailsQueryRequest.Predicate::dimension, ConversationDetailsQueryRequest.Predicate::value)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("mediaType", "voice"),
                        org.assertj.core.groups.Tuple.tuple("queueId", "q-2002")
                );
    }

    @Test
    void conversationBuilderOmitsEmptyFilters() {
        ConversationDetailsQueryRequest req = ConversationDetailsQueryRequest.builder("2026-12-01T00:00:00Z/2026-12-02T00:00:00Z")
                .externalTag(null)
                .mediaType("  ")
                .queueId("")
                .build();

        assertThat(req.conversationFilters()).isEmpty();
        assertThat(req.segmentFilters()).isEmpty();
    }

    @Test
    void queueObservationFactoryBuildsOrFilterWithDefaultMetrics() {
        QueueObservationQueryRequest req = QueueObservationQueryRequest.forQueues(List.of("q-1", " ", "q-2"));

        assertThat(req.filter().type()).isEqualTo("or");
        assertThat(req.filter().predicates())
                .extracting(QueueObservationQueryRequest.Predicate::value)
                .containsExactly("q-1", "q-2");
        assertThat(req.metrics()).containsExactly("oWaiting", "oInteracting", "oOnQueueUsers");
    }

    @Test
    void genesysIntervalClampsSyncWindowAndValidatesRange() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-29T12:00:00.789Z"), ZoneOffset.UTC);

        assertThat(GenesysInterval.clampSyncDays(0)).isEqualTo(1);
        assertThat(GenesysInterval.clampSyncDays(90)).isEqualTo(31);
        assertThat(GenesysInterval.lastDays(90, clock))
                .isEqualTo("2026-11-28T12:00:00Z/2026-12-29T12:00:00Z");
        assertThat(GenesysInterval.lastDays(0, clock))
                .isEqualTo("2026-12-28T12:00:00Z/2026-12-29T12:00:00Z");

        assertThatThrownBy(() -> GenesysInterval.between(
                Instant.parse("2026-12-29T12:00:00Z"),
                Instant.parse("2026-12-29T12:00:00Z")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void genesysPropertiesStripsTrailingSlashesFromCustomBaseUrls() {
        GenesysProperties props = new GenesysProperties(
                true,
                "mypurecloud.ie",
                "http://wiremock:8080/// ",
                "https://auth.internal.local/",
                new GenesysProperties.OAuth("id", "secret", Duration.ofMinutes(5)),
                null,
                null,
                null,
                null,
                null,
                null
        );

        assertThat(props.resolvedApiBaseUrl()).isEqualTo("http://wiremock:8080");
        assertThat(props.resolvedAuthBaseUrl()).isEqualTo("https://auth.internal.local");
    }
}
