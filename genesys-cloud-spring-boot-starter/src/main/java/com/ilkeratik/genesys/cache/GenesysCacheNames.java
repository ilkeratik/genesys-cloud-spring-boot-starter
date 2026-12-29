package com.ilkeratik.genesys.cache;

import java.util.List;

/**
 * Shared constants for the starter's isolated Caffeine cache manager and cache regions.
 */
public final class GenesysCacheNames {

    public static final String CACHE_MANAGER = "genesysCacheManager";

    public static final String ORGANIZATION = "genesys-organization";
    public static final String DIVISIONS = "genesys-divisions";
    public static final String ROUTING_METADATA = "genesys-routing-metadata";
    public static final String QUEUES = "genesys-queues";
    public static final String QUEUE_MEMBERS = "genesys-queue-members";
    public static final String USERS = "genesys-users";
    public static final String USER_PRESENCE = "genesys-user-presence";
    public static final String LIVE_METRICS = "genesys-live-metrics";
    public static final String DATATABLES = "genesys-datatables";
    public static final String CONTACTS = "genesys-contacts";

    public static final List<String> ALL = List.of(
            ORGANIZATION,
            DIVISIONS,
            ROUTING_METADATA,
            QUEUES,
            QUEUE_MEMBERS,
            USERS,
            USER_PRESENCE,
            LIVE_METRICS,
            DATATABLES,
            CONTACTS
    );

    private GenesysCacheNames() {
    }
}
