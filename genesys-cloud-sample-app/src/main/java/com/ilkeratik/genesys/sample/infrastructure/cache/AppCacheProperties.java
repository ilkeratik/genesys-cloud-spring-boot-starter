package com.ilkeratik.genesys.sample.infrastructure.cache;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.cache")
public record AppCacheProperties(
        @NotNull Duration organizationTtl,
        @Min(1) int organizationMaxSize,
        @NotNull Duration divisionsTtl,
        @Min(1) int divisionsMaxSize,
        @NotNull Duration routingMetadataTtl,
        @Min(1) int routingMetadataMaxSize,
        @NotNull Duration queuesTtl,
        @Min(1) int queuesMaxSize,
        @NotNull Duration queueMembersTtl,
        @Min(1) int queueMembersMaxSize,
        @NotNull Duration usersTtl,
        @Min(1) int usersMaxSize,
        @NotNull Duration presenceTtl,
        @Min(1) int presenceMaxSize,
        @NotNull Duration liveMetricsTtl,
        @Min(1) int liveMetricsMaxSize,
        @NotNull Duration datatablesTtl,
        @Min(1) int datatablesMaxSize
) {
    public AppCacheProperties {
        organizationTtl = organizationTtl == null ? Duration.ofMinutes(30) : organizationTtl;
        organizationMaxSize = organizationMaxSize <= 0 ? 10 : organizationMaxSize;
        divisionsTtl = divisionsTtl == null ? Duration.ofMinutes(15) : divisionsTtl;
        divisionsMaxSize = divisionsMaxSize <= 0 ? 200 : divisionsMaxSize;
        routingMetadataTtl = routingMetadataTtl == null ? Duration.ofMinutes(10) : routingMetadataTtl;
        routingMetadataMaxSize = routingMetadataMaxSize <= 0 ? 1000 : routingMetadataMaxSize;
        queuesTtl = queuesTtl == null ? Duration.ofMinutes(5) : queuesTtl;
        queuesMaxSize = queuesMaxSize <= 0 ? 1000 : queuesMaxSize;
        queueMembersTtl = queueMembersTtl == null ? Duration.ofMinutes(1) : queueMembersTtl;
        queueMembersMaxSize = queueMembersMaxSize <= 0 ? 1000 : queueMembersMaxSize;
        usersTtl = usersTtl == null ? Duration.ofMinutes(2) : usersTtl;
        usersMaxSize = usersMaxSize <= 0 ? 2000 : usersMaxSize;
        presenceTtl = presenceTtl == null ? Duration.ofSeconds(15) : presenceTtl;
        presenceMaxSize = presenceMaxSize <= 0 ? 2000 : presenceMaxSize;
        liveMetricsTtl = liveMetricsTtl == null ? Duration.ofSeconds(10) : liveMetricsTtl;
        liveMetricsMaxSize = liveMetricsMaxSize <= 0 ? 500 : liveMetricsMaxSize;
        datatablesTtl = datatablesTtl == null ? Duration.ofMinutes(5) : datatablesTtl;
        datatablesMaxSize = datatablesMaxSize <= 0 ? 1000 : datatablesMaxSize;
    }
}
