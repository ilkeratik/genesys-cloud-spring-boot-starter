package com.ilkeratik.genesys.sample.domain.port;

import com.ilkeratik.genesys.sample.domain.model.RawInteraction;
import java.util.List;

/**
 * Outbound port for fetching customer interaction snapshots from the contact center platform.
 */
public interface InteractionHistoryPort {

    List<RawInteraction> findByExternalTag(String crmId, String interval, String mediaType, String queueId);
}
