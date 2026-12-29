package com.ilkeratik.genesys.sample.application;

import com.ilkeratik.genesys.sample.domain.model.CrmCustomer;
import com.ilkeratik.genesys.sample.domain.model.CrmNote;
import com.ilkeratik.genesys.sample.domain.model.CustomerInteractionHistory;
import com.ilkeratik.genesys.sample.domain.model.CustomerNotFoundException;
import com.ilkeratik.genesys.sample.domain.model.CustomerProfile;
import com.ilkeratik.genesys.sample.domain.model.EnrichedInteraction;
import com.ilkeratik.genesys.sample.domain.model.RawInteraction;
import com.ilkeratik.genesys.sample.domain.port.ExternalCrmPort;
import com.ilkeratik.genesys.sample.domain.port.InteractionHistoryPort;
import com.ilkeratik.genesys.sample.domain.port.RoutingDirectoryPort;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Pure application-layer use case orchestrating domain ports.
 * Contains zero Spring Web, Feign, Genesys DTO, or caching imports.
 */
@Service
public class CustomerHistoryUseCase {

    private static final int MAX_SYNC_ANALYTICS_DAYS = 31;

    private final ExternalCrmPort crmPort;
    private final InteractionHistoryPort historyPort;
    private final RoutingDirectoryPort directoryPort;
    private final Clock clock;

    public CustomerHistoryUseCase(
            ExternalCrmPort crmPort,
            InteractionHistoryPort historyPort,
            RoutingDirectoryPort directoryPort,
            Clock clock
    ) {
        this.crmPort = crmPort;
        this.historyPort = historyPort;
        this.directoryPort = directoryPort;
        this.clock = clock;
    }

    public List<CrmCustomer> searchCustomers(String query) {
        return crmPort.searchCustomers(query);
    }

    public CustomerProfile getCustomerProfile(String crmId) {
        CrmCustomer customer = crmPort.findByCrmId(crmId)
                .orElseThrow(() -> new CustomerNotFoundException(crmId));
        List<CrmNote> notes = crmPort.findNotesByCrmId(customer.crmId());
        return new CustomerProfile(customer, notes);
    }

    public CrmNote addCustomerNote(String crmId, String text, String author) {
        CrmCustomer customer = crmPort.findByCrmId(crmId)
                .orElseThrow(() -> new CustomerNotFoundException(crmId));
        String resolvedAuthor = (author == null || author.isBlank()) ? "Agent" : author.trim();
        return crmPort.addNote(customer.crmId(), text.trim(), resolvedAuthor);
    }

    public CustomerInteractionHistory getCustomerHistory(
            String crmId,
            int days,
            String mediaType,
            String queueId
    ) {
        String normalizedCrmId = crmId.trim();
        int clampedDays = Math.max(1, Math.min(days, MAX_SYNC_ANALYTICS_DAYS));
        Instant end = Instant.now(clock);
        Instant start = end.minus(clampedDays, ChronoUnit.DAYS);
        String interval = start.truncatedTo(ChronoUnit.SECONDS) + "/" + end.truncatedTo(ChronoUnit.SECONDS);

        List<RawInteraction> rawInteractions = historyPort.findByExternalTag(
                normalizedCrmId, interval, mediaType, queueId);

        Map<String, String> queueNames = directoryPort.queueNamesById();
        Map<String, String> wrapupNames = directoryPort.wrapupNamesById();
        Map<String, String> agentCache = new LinkedHashMap<>();

        String requestedMedia = normalizeMediaType(mediaType);
        String requestedQueue = (queueId == null || queueId.isBlank()) ? null : queueId.trim();

        List<EnrichedInteraction> interactions = rawInteractions.stream()
                .map(raw -> enrich(raw, queueNames, wrapupNames, agentCache))
                .filter(i -> requestedMedia == null || requestedMedia.equals(normalizeMediaType(i.mediaType())))
                .filter(i -> requestedQueue == null || requestedQueue.equals(i.queueId()))
                .sorted(Comparator.comparing(
                        i -> i.startTime() == null ? "" : i.startTime(),
                        Comparator.reverseOrder()))
                .toList();

        Map<String, Long> channelBreakdown = interactions.stream()
                .collect(Collectors.groupingBy(
                        i -> i.mediaType() == null ? "unknown" : i.mediaType(),
                        LinkedHashMap::new,
                        Collectors.counting()));

        long handleCount = interactions.stream().filter(i -> i.handleTimeMs() != null && i.handleTimeMs() > 0).count();
        long handleSum = interactions.stream()
                .mapToLong(i -> i.handleTimeMs() == null ? 0L : i.handleTimeMs())
                .sum();
        Long avgHandleTimeMs = handleCount > 0 ? handleSum / handleCount : null;
        String lastInteractionAt = interactions.isEmpty() ? null : interactions.getFirst().startTime();

        return new CustomerInteractionHistory(
                normalizedCrmId,
                interval,
                clampedDays,
                interactions.size(),
                avgHandleTimeMs,
                lastInteractionAt,
                channelBreakdown,
                interactions
        );
    }

    private String normalizeMediaType(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String lower = value.trim().toLowerCase(java.util.Locale.ROOT);
        return "call".equals(lower) ? "voice" : lower;
    }

    private EnrichedInteraction enrich(
            RawInteraction raw,
            Map<String, String> queueNames,
            Map<String, String> wrapupNames,
            Map<String, String> localAgentCache
    ) {
        String queueName = raw.queueId() == null ? null : queueNames.getOrDefault(raw.queueId(), raw.queueId());
        String wrapUpName = raw.wrapUpCode() == null ? null : wrapupNames.getOrDefault(raw.wrapUpCode(), raw.wrapUpCode());
        String agentName = null;
        if (raw.agentId() != null) {
            agentName = localAgentCache.computeIfAbsent(
                    raw.agentId(),
                    id -> directoryPort.resolveAgentName(id, raw.agentFallbackName())
            );
        }
        return new EnrichedInteraction(
                raw.conversationId(),
                raw.externalTag(),
                raw.startTime(),
                raw.endTime(),
                raw.mediaType(),
                raw.direction(),
                raw.ani(),
                raw.dnis(),
                raw.queueId(),
                queueName,
                raw.agentId(),
                agentName,
                raw.wrapUpCode(),
                wrapUpName,
                raw.wrapUpNote(),
                raw.disconnectType(),
                raw.handleTimeMs(),
                raw.talkTimeMs(),
                raw.acwTimeMs(),
                raw.waitTimeMs(),
                raw.ivrTimeMs(),
                raw.heldTimeMs()
        );
    }
}
