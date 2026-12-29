package com.ilkeratik.genesys.sample.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ilkeratik.genesys.sample.domain.model.CrmCustomer;
import com.ilkeratik.genesys.sample.domain.model.CrmNote;
import com.ilkeratik.genesys.sample.domain.model.CustomerInteractionHistory;
import com.ilkeratik.genesys.sample.domain.model.CustomerNotFoundException;
import com.ilkeratik.genesys.sample.domain.model.RawInteraction;
import com.ilkeratik.genesys.sample.domain.port.ExternalCrmPort;
import com.ilkeratik.genesys.sample.domain.port.InteractionHistoryPort;
import com.ilkeratik.genesys.sample.domain.port.RoutingDirectoryPort;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * Pure domain/application unit test: zero Spring context, zero Feign, zero WireMock.
 */
class CustomerHistoryUseCaseTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-29T12:00:00Z"), ZoneOffset.UTC);

    @Test
    void clampsWindowDaysEnrichesNamesAndComputesSummaryMetrics() {
        AtomicInteger agentLookups = new AtomicInteger();

        ExternalCrmPort crm = new StubCrmPort();
        InteractionHistoryPort history = (crmId, interval, mediaType, queueId) -> {
            assertThat(crmId).isEqualTo("CRM-10482");
            assertThat(interval).isEqualTo("2026-11-28T12:00:00Z/2026-12-29T12:00:00Z");
            return List.of(
                    new RawInteraction("c-1", "CRM-10482", "2026-12-28T10:00:00Z", "2026-12-28T10:05:00Z",
                            "voice", "inbound", null, null, "q-1", "u-1", "Fallback", "wu-1", "Done", "peer",
                            300_000L, 250_000L, 50_000L, 10_000L, 20_000L, 15_000L),
                    new RawInteraction("c-2", "CRM-10482", "2026-12-20T10:00:00Z", "2026-12-20T10:08:00Z",
                            "chat", "inbound", null, null, "q-2", "u-1", "Fallback", "wu-2", "Invoice", "client",
                            500_000L, 420_000L, 80_000L, 30_000L, 0L, 0L)
            );
        };
        RoutingDirectoryPort directory = new RoutingDirectoryPort() {
            @Override
            public Map<String, String> queueNamesById() {
                return Map.of("q-1", "VIP_Voice", "q-2", "Billing_Chat");
            }

            @Override
            public Map<String, String> wrapupNamesById() {
                return Map.of("wu-1", "Resolved", "wu-2", "Billing");
            }

            @Override
            public String resolveAgentName(String userId, String fallbackName) {
                agentLookups.incrementAndGet();
                return "Sofia Martins";
            }
        };

        CustomerHistoryUseCase useCase = new CustomerHistoryUseCase(crm, history, directory, FIXED_CLOCK);
        CustomerInteractionHistory result = useCase.getCustomerHistory(" CRM-10482 ", 90, null, null);

        assertThat(result.crmId()).isEqualTo("CRM-10482");
        assertThat(result.windowDays()).isEqualTo(31);
        assertThat(result.totalInteractions()).isEqualTo(2);
        assertThat(result.avgHandleTimeMs()).isEqualTo(400_000L);
        assertThat(result.channelBreakdown()).containsEntry("voice", 1L).containsEntry("chat", 1L);
        assertThat(result.interactions().getFirst().queueName()).isEqualTo("VIP_Voice");
        assertThat(result.interactions().getFirst().wrapUpName()).isEqualTo("Resolved");
        assertThat(result.interactions().getFirst().agentName()).isEqualTo("Sofia Martins");
        // Local per-request memoization ensures u-1 is resolved once across both rows.
        assertThat(agentLookups.get()).isEqualTo(1);
    }

    @Test
    void throwsDomainExceptionWhenCustomerMissing() {
        CustomerHistoryUseCase useCase = new CustomerHistoryUseCase(
                new StubCrmPort(),
                (id, interval, media, queue) -> List.of(),
                new RoutingDirectoryPort() {
                    @Override public Map<String, String> queueNamesById() { return Map.of(); }
                    @Override public Map<String, String> wrapupNamesById() { return Map.of(); }
                    @Override public String resolveAgentName(String id, String fallback) { return fallback; }
                },
                FIXED_CLOCK
        );

        assertThatThrownBy(() -> useCase.getCustomerProfile("CRM-MISSING"))
                .isInstanceOf(CustomerNotFoundException.class)
                .hasMessageContaining("CRM-MISSING");

        assertThatThrownBy(() -> useCase.addCustomerNote("CRM-MISSING", "Callback requested", "Sofia"))
                .isInstanceOf(CustomerNotFoundException.class)
                .hasMessageContaining("CRM-MISSING");
    }

    @Test
    void filtersByNormalizedMediaTypeAndQueueIdAndAddsCrmNote() {
        StubCrmPort crm = new StubCrmPort();
        crm.seedCustomer("CRM-10482");
        InteractionHistoryPort history = (id, interval, media, queue) -> List.of(
                new RawInteraction("c-1", "CRM-10482", "2026-12-28T10:00:00Z", "2026-12-28T10:05:00Z",
                        "voice", "inbound", null, null, "q-1", "u-1", "Sofia", "wu-1", "Done", "peer",
                        120_000L, 100_000L, 20_000L, 5_000L, 10_000L, 0L),
                new RawInteraction("c-2", "CRM-10482", "2026-12-27T10:00:00Z", "2026-12-27T10:04:00Z",
                        "chat", "inbound", null, null, "q-2", "u-1", "Sofia", "wu-2", "Done", "client",
                        180_000L, 150_000L, 30_000L, 5_000L, 0L, 0L)
        );
        RoutingDirectoryPort directory = new RoutingDirectoryPort() {
            @Override public Map<String, String> queueNamesById() { return Map.of("q-1", "VIP_Voice", "q-2", "Billing_Chat"); }
            @Override public Map<String, String> wrapupNamesById() { return Map.of(); }
            @Override public String resolveAgentName(String id, String fallback) { return fallback; }
        };

        CustomerHistoryUseCase useCase = new CustomerHistoryUseCase(crm, history, directory, FIXED_CLOCK);

        CustomerInteractionHistory filtered = useCase.getCustomerHistory("CRM-10482", 30, "call", "q-1");
        assertThat(filtered.totalInteractions()).isEqualTo(1);
        assertThat(filtered.interactions().getFirst().conversationId()).isEqualTo("c-1");

        CrmNote note = useCase.addCustomerNote("CRM-10482", "  Follow up tomorrow  ", "  ");
        assertThat(note.author()).isEqualTo("Agent");
        assertThat(note.text()).isEqualTo("Follow up tomorrow");
    }

    private static class StubCrmPort implements ExternalCrmPort {
        private final java.util.Map<String, CrmCustomer> customers = new java.util.HashMap<>();
        void seedCustomer(String crmId) {
            customers.put(crmId, new CrmCustomer(crmId, "Sofia", "Mendes", "Ops", "Acme", "s@acme.eu", "+351", "Platinum", "PT", "AC-1", "voice", "Verified", "MFA", "2026-12-29T00:00:00Z"));
        }
        @Override public List<CrmCustomer> searchCustomers(String query) { return List.copyOf(customers.values()); }
        @Override public Optional<CrmCustomer> findByCrmId(String crmId) { return Optional.ofNullable(customers.get(crmId)); }
        @Override public List<CrmNote> findNotesByCrmId(String crmId) { return List.of(); }
        @Override public CrmNote addNote(String crmId, String text, String author) {
            return new CrmNote("n-1", crmId, text, author, "2026-12-29T12:00:00Z");
        }
    }
}
