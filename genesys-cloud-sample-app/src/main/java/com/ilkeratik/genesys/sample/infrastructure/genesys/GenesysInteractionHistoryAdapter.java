package com.ilkeratik.genesys.sample.infrastructure.genesys;

import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest;
import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest.ConversationFilter;
import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest.PagingSpec;
import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest.Predicate;
import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest.SegmentFilter;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse.ConversationSummary;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse.MetricDetail;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse.ParticipantDetail;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse.SegmentDetail;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse.SessionDetail;
import com.ilkeratik.genesys.sample.domain.model.RawInteraction;
import com.ilkeratik.genesys.sample.domain.port.InteractionHistoryPort;
import com.ilkeratik.genesys.service.GenesysAnalyticsService;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Outbound adapter translating {@link InteractionHistoryPort} queries into Genesys Cloud
 * Analytics requests using {@code conversationFilters.externalTag} (EU zero-PII-in-Genesys).
 */
@Component
public class GenesysInteractionHistoryAdapter implements InteractionHistoryPort {

    private final GenesysAnalyticsService analyticsService;

    public GenesysInteractionHistoryAdapter(GenesysAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @Override
    public List<RawInteraction> findByExternalTag(String crmId, String interval, String mediaType, String queueId) {
        List<ConversationFilter> conversationFilters = List.of(
                new ConversationFilter("and", List.of(Predicate.dimension("externalTag", "matches", crmId)))
        );

        List<Predicate> segmentPredicates = new ArrayList<>();
        if (mediaType != null && !mediaType.isBlank()) {
            segmentPredicates.add(Predicate.dimension("mediaType", "matches", mediaType.trim().toLowerCase()));
        }
        if (queueId != null && !queueId.isBlank()) {
            segmentPredicates.add(Predicate.dimension("queueId", "matches", queueId.trim()));
        }
        List<SegmentFilter> segmentFilters = segmentPredicates.isEmpty()
                ? List.of()
                : List.of(new SegmentFilter("and", segmentPredicates));

        ConversationDetailsQueryRequest request = new ConversationDetailsQueryRequest(
                interval,
                new PagingSpec(50, 1),
                "desc",
                "conversationStart",
                conversationFilters,
                segmentFilters
        );

        ConversationDetailsQueryResponse response = analyticsService.queryConversationDetails(request);
        List<ConversationSummary> conversations = response != null && response.conversations() != null
                ? response.conversations()
                : List.of();
        return conversations.stream().map(this::toRawInteraction).toList();
    }

    private RawInteraction toRawInteraction(ConversationSummary conv) {
        String mediaType = "unknown";
        String direction = conv.originatingDirection();
        String ani = null;
        String dnis = null;
        String queueId = null;
        String agentId = null;
        String agentFallbackName = null;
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
                agentFallbackName = p.participantName();
            }
            for (SessionDetail s : p.sessions() == null ? List.<SessionDetail>of() : p.sessions()) {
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

        return new RawInteraction(
                conv.conversationId(),
                conv.externalTag(),
                conv.conversationStart(),
                conv.conversationEnd(),
                mediaType,
                direction,
                ani,
                dnis,
                queueId,
                agentId,
                agentFallbackName,
                wrapUpCode,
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
}
