package com.ilkeratik.genesys.sample.infrastructure.genesys;

import com.ilkeratik.genesys.error.GenesysNotFoundException;
import com.ilkeratik.genesys.model.GenesysPage;
import com.ilkeratik.genesys.model.GenesysQueue;
import com.ilkeratik.genesys.model.GenesysUser;
import com.ilkeratik.genesys.model.GenesysWrapupCode;
import com.ilkeratik.genesys.sample.domain.port.RoutingDirectoryPort;
import com.ilkeratik.genesys.sample.infrastructure.cache.CachedGenesysDirectory;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Outbound adapter implementing {@link RoutingDirectoryPort} through {@link CachedGenesysDirectory}
 * so every lookup traverses the Spring {@code @Cacheable} AOP proxy (no self-invocation bypass).
 */
@Component
public class GenesysRoutingDirectoryAdapter implements RoutingDirectoryPort {

    private final CachedGenesysDirectory cachedDirectory;

    public GenesysRoutingDirectoryAdapter(CachedGenesysDirectory cachedDirectory) {
        this.cachedDirectory = cachedDirectory;
    }

    @Override
    public Map<String, String> queueNamesById() {
        List<GenesysQueue> queues = cachedDirectory.listAllQueues();
        if (queues == null) return Map.of();
        Map<String, String> map = new LinkedHashMap<>();
        for (GenesysQueue q : queues) {
            if (q.id() != null && q.name() != null) {
                map.put(q.id(), q.name());
            }
        }
        return map;
    }

    @Override
    public Map<String, String> wrapupNamesById() {
        GenesysPage<GenesysWrapupCode> page = cachedDirectory.listWrapupCodes(1, 100, null);
        if (page == null || page.entities() == null) return Map.of();
        Map<String, String> map = new LinkedHashMap<>();
        for (GenesysWrapupCode w : page.entities()) {
            if (w.id() != null && w.name() != null) {
                map.put(w.id(), w.name());
            }
        }
        return map;
    }

    @Override
    public String resolveAgentName(String userId, String fallbackName) {
        try {
            GenesysUser user = cachedDirectory.getUser(userId, null);
            return (user != null && user.name() != null && !user.name().isBlank())
                    ? user.name()
                    : (fallbackName != null ? fallbackName : userId);
        } catch (GenesysNotFoundException ex) {
            return fallbackName != null ? fallbackName : userId;
        }
    }
}
