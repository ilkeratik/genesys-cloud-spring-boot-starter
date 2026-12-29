package com.ilkeratik.genesys.service;

import com.ilkeratik.genesys.model.GenesysPage;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bounded auto-pagination helper for Genesys Cloud list endpoints.
 * Stops cleanly at {@code pageCount}, empty entity lists, null {@code nextUri},
 * or {@code maxPages} so callers never accidentally burn API quota on huge orgs.
 */
public final class GenesysPagination {

    private static final Logger log = LoggerFactory.getLogger(GenesysPagination.class);

    private GenesysPagination() {
    }

    public static <T> List<T> fetchAll(IntFunction<GenesysPage<T>> pageFetcher, int maxPages) {
        if (maxPages < 1) {
            throw new IllegalArgumentException("maxPages must be >= 1");
        }
        List<T> all = new ArrayList<>();
        for (int page = 1; page <= maxPages; page++) {
            GenesysPage<T> result = pageFetcher.apply(page);
            if (result == null || result.entities() == null || result.entities().isEmpty()) {
                break;
            }
            all.addAll(result.entities());

            boolean reachedLastPageCount = result.pageCount() != null && page >= result.pageCount();
            boolean missingNextUri = result.pageCount() == null && (result.nextUri() == null || result.nextUri().isBlank());
            if (reachedLastPageCount || missingNextUri) {
                break;
            }
            if (page == maxPages) {
                log.warn("GenesysPagination stopped at configured maxPages={} ({} items collected)", maxPages, all.size());
            }
        }
        return List.copyOf(all);
    }
}
