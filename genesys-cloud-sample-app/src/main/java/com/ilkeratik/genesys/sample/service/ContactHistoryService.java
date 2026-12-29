package com.ilkeratik.genesys.sample.service;

import com.ilkeratik.genesys.error.GenesysNotFoundException;
import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest;
import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest.PagingSpec;
import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest.Predicate;
import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest.SegmentFilter;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse.ConversationSummary;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse.MetricDetail;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse.ParticipantDetail;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse.SegmentDetail;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse.SessionDetail;
import com.ilkeratik.genesys.model.GenesysContactNote;
import com.ilkeratik.genesys.model.GenesysExternalContact;
import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.model.GenesysQueue;
import com.ilkeratik.genesys.model.GenesysUser;
import com.ilkeratik.genesys.model.GenesysWrapupCode;
import com.ilkeratik.genesys.service.GenesysAnalyticsService;
import com.ilkeratik.genesys.service.GenesysExternalContactsService;
import com.ilkeratik.genesys.service.GenesysRoutingService;
import com.ilkeratik.genesys.service.GenesysUsersService;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class ContactHistoryService {

    private static final int MAX_SYNC_ANALYTICS_DAYS = 31;

    private final GenesysExternalContactsService contactsService;
    private final GenesysAnalyticsService analyticsService;
    private final GenesysRoutingService routingService;
    private final GenesysUsersService usersService;
    private final Clock clock;

    public ContactHistoryService(
            GenesysExternalContactsService contactsService,
            GenesysAnalyticsService analyticsService,
            GenesysRoutingService routingService,
            GenesysUsersService usersService,
            Clock clock
    ) {
        this.contactsService = contactsService;
        this.analyticsService = analyticsService;
        this.routingService = routingService;
        this.usersService = usersService;
        this.clock = clock;
    }

    public GenesysPage<GenesysExternalContact> searchContacts(int pageNumber, int pageSize, String query) {
        return contactsService.listContacts(pageNumber, pageSize, query);
    }

    public ContactProfileResponse getContactProfile(String contactId) {
        GenesysExternalContact contact = contactsService.getContact(contactId);
        GenesysPage<GenesysContactNote> notesPage = contactsService.listContactNotes(contactId, 1, 25);
        List<GenesysContactNote> notes = notesPage != null && notesPage.entities() != null
                ? notesPage.entities()
                : List.of();
        return new ContactProfileResponse(contact, notes);
    }

    public ContactHistoryResponse getContactHistory(String contactId, int days, String mediaType, String queueId) {
        int clampedDays = Math.max(1, Math.min(days, MAX_SYNC_ANALYTICS_DAYS));
        Instant end = Instant.now(clock);
        Instant start = end.minus(clampedDays, ChronoUnit.DAYS);
        String interval = start.truncatedTo(ChronoUnit.SECONDS) + "/" + end.truncatedTo(ChronoUnit.SECONDS);

        List<Predicate> predicates = new ArrayList<>();
        predicates.add(Predicate.dimension("externalContactId", "matches", contactId));
        if (mediaType != null && !mediaType.isBlank()) {
            predicates.add(Predicate.dimension("mediaType", "matches", mediaType.trim().toLowerCase()));
        }
        if (queueId != null && !queueId.isBlank()) {
            predicates.add(Predicate.dimension("queueId", "matches", queueId.trim()));
        }

        ConversationDetailsQueryRequest request = new ConversationDetailsQueryRequest(
                interval,
                new PagingSpec(50, 1),
                "desc",
                "conversationStart",
                List.of(new SegmentFilter("and", predicates))
        );

        ConversationDetailsQueryResponse response = analyticsService.queryConversationDetails(request);
        List<ConversationSummary> rawConversations = response != null && response.conversations() != null
                ? response.conversations()
                : List.of();

        // Resolve IDs via starter-cached routing/users lookups (zero N+1 upstream fan-out).
        Map<String, String> queueNames = loadQueueNameMap();
        Map<String, String> wrapupNames = loadWrapupNameMap();
        Map<String, String> agentNameCache = new LinkedHashMap<>();

        List<EnrichedInteraction> interactions = rawConversations.stream()
                .map(conv -> enrichConversation(conv, queueNames, wrapupNames, agentNameCache))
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

        return new ContactHistoryResponse(
                contactId,
                interval,
                clampedDays,
                interactions.size(),
                avgHandleTimeMs,
                lastInteractionAt,
                channelBreakdown,
                interactions
        );
    }

    private EnrichedInteraction enrichConversation(
            ConversationSummary conv,
            Map<String, String> queueNames,
            Map<String, String> wrapupNames,
            Map<String, String> agentNameCache
    ) {
        String mediaType = "unknown";
        String direction = conv.originatingDirection();
        String ani = null;
        String dnis = null;
        String queueId = null;
        String agentId = null;
        String agentName = null;
        String wrapUpCode = null;
        String wrapUpNote = null;
        String disconnectType = null;
        Long handleTimeMs = null;
        Long talkTimeMs = null;
        Long acwTimeMs = null;
        Long waitTimeMs = null;
        Long ivrTimeMs = null;
        Long heldTimeMs = null;

        List<ParticipantDetail> participants = conv.participants() == null ? List.of() : conv.participants();
        for (ParticipantDetail p : participants) {
            if ("agent".equalsIgnoreCase(p.purpose()) && p.userId() != null) {
                agentId = p.userId();
                agentName = resolveAgentName(p.userId(), p.participantName(), agentNameCache);
            }
            List<SessionDetail> sessions = p.sessions() == null ? List.of() : p.sessions();
            for (SessionDetail s : sessions) {
                if (s.mediaType() != null && "unknown".equals(mediaType)) {
                    mediaType = s.mediaType();
                }
                if (s.direction() != null && direction == null) {
                    direction = s.direction();
                }
                if (s.ani() != null && ani == null) {
                    ani = s.ani();
                }
                if (s.dnis() != null && dnis == null) {
                    dnis = s.dnis();
                }
                for (SegmentDetail seg : s.segments() == null ? List.<SegmentDetail>of() : s.segments()) {
                    if (seg.queueId() != null && queueId == null) {
                        queueId = seg.queueId();
                    }
                    if (seg.wrapUpCode() != null) {
                        wrapUpCode = seg.wrapUpCode();
                    }
                    if (seg.wrapUpNote() != null) {
                        wrapUpNote = seg.wrapUpNote();
                    }
                    if (seg.disconnectType() != null) {
                        disconnectType = seg.disconnectType();
                    }
                }
                for (MetricDetail m : s.metrics() == null ? List.<MetricDetail>of() : s.metrics()) {
                    if (m.name() == null || m.value() == null) continue;
                    switch (m.name()) {
                        case "tHandle" -> handleTimeMs = m.value();
                        case "tTalk", "tTalkComplete" -> talkTimeMs = m.value();
                        case "tAcw" -> acwTimeMs = m.value();
                        case "tWait", "tAnswered" -> waitTimeMs = m.value();
                        case "tIvr" -> ivrTimeMs = m.value();
                        case "tHeld", "tHeldComplete" -> heldTimeMs = m.value();
                        default -> { }
                    }
                }
            }
        }

        String queueName = queueId == null ? null : queueNames.getOrDefault(queueId, queueId);
        String wrapUpName = wrapUpCode == null ? null : wrapupNames.getOrDefault(wrapUpCode, wrapUpCode);

        return new EnrichedInteraction(
                conv.conversationId(),
                conv.conversationStart(),
                conv.conversationEnd(),
                mediaType,
                direction,
                ani,
                dnis,
                queueId,
                queueName,
                agentId,
                agentName,
                wrapUpCode,
                wrapUpName,
                wrapUpNote,
                disconnectType,
                handleTimeMs,
                talkTimeMs,
                acwTimeMs,
                waitTimeMs,
                ivrTimeMs,
                heldTimeMs
        );
    }

    private Map<String, String> loadQueueNameMap() {
        List<GenesysQueue> queues = routingService.listAllQueues();
        if (queues == null) return Map.of();
        Map<String, String> map = new LinkedHashMap<>();
        for (GenesysQueue q : queues) {
            if (q.id() != null && q.name() != null) {
                map.put(q.id(), q.name());
            }
        }
        return map;
    }

    private Map<String, String> loadWrapupNameMap() {
        GenesysPage<GenesysWrapupCode> page = routingService.listWrapupCodes(1, 100, null);
        if (page == null || page.entities() == null) return Map.of();
        Map<String, String> map = new LinkedHashMap<>();
        for (GenesysWrapupCode w : page.entities()) {
            if (w.id() != null && w.name() != null) {
                map.put(w.id(), w.name());
            }
        }
        return map;
    }

    private String resolveAgentName(String userId, String fallbackName, Map<String, String> localCache) {
        if (localCache.containsKey(userId)) {
            return localCache.get(userId);
        }
        String resolved;
        try {
            GenesysUser user = usersService.getUser(userId, null);
            resolved = (user != null && user.name() != null && !user.name().isBlank())
                    ? user.name()
                    : (fallbackName != null ? fallbackName : userId);
        } catch (GenesysNotFoundException ex) {
            resolved = fallbackName != null ? fallbackName : userId;
        }
        localCache.put(userId, resolved);
        return resolved;
    }

    public record ContactProfileResponse(
            GenesysExternalContact contact,
            List<GenesysContactNote> notes
    ) {}

    public record ContactHistoryResponse(
            String contactId,
            String interval,
            int windowDays,
            int totalInteractions,
            Long avgHandleTimeMs,
            String lastInteractionAt,
            Map<String, Long> channelBreakdown,
            List<EnrichedInteraction> interactions
    ) {}

    public record EnrichedInteraction(
            String conversationId,
            String startTime,
            String endTime,
            String mediaType,
            String direction,
            String ani,
            String dnis,
            String queueId,
            String queueName,
            String agentId,
            String agentName,
            String wrapUpCode,
            String wrapUpName,
            String wrapUpNote,
            String disconnectType,
            Long handleTimeMs,
            Long talkTimeMs,
            Long acwTimeMs,
            Long waitTimeMs,
            Long ivrTimeMs,
            Long heldTimeMs
    ) {}
}
