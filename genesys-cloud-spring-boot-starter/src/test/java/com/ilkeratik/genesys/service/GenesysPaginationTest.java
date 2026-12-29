package com.ilkeratik.genesys.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ilkeratik.genesys.model.GenesysPage;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class GenesysPaginationTest {

    @Test
    void fetchesAllPagesUntilPageCount() {
        AtomicInteger calls = new AtomicInteger();
        List<String> items = GenesysPagination.fetchAll(page -> {
            calls.incrementAndGet();
            return switch (page) {
                case 1 -> new GenesysPage<>(List.of("q1", "q2"), 2, 1, 5L, 3, "/next?page=2", null);
                case 2 -> new GenesysPage<>(List.of("q3", "q4"), 2, 2, 5L, 3, "/next?page=3", null);
                default -> new GenesysPage<>(List.of("q5"), 2, 3, 5L, 3, null, null);
            };
        }, 10);

        assertThat(items).containsExactly("q1", "q2", "q3", "q4", "q5");
        assertThat(calls.get()).isEqualTo(3);
    }

    @Test
    void stopsAtMaxPagesSafetyCap() {
        AtomicInteger calls = new AtomicInteger();
        List<String> items = GenesysPagination.fetchAll(page -> {
            calls.incrementAndGet();
            return new GenesysPage<>(List.of("item-" + page), 1, page, 999L, 999, "/next", null);
        }, 3);

        assertThat(items).containsExactly("item-1", "item-2", "item-3");
        assertThat(calls.get()).isEqualTo(3);
    }
}
