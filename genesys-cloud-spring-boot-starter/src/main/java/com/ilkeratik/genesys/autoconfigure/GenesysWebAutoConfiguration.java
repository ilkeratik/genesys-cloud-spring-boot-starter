package com.ilkeratik.genesys.autoconfigure;

import com.ilkeratik.genesys.error.GenesysProblemDetailAdvice;
import com.ilkeratik.genesys.logging.CorrelationAndAuditFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;

@AutoConfiguration(after = GenesysCloudAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "genesys", name = "enabled", havingValue = "true", matchIfMissing = true)
public class GenesysWebAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "genesys.web", name = "correlation-filter-enabled", havingValue = "true", matchIfMissing = true)
    public CorrelationAndAuditFilter genesysCorrelationAndAuditFilter() {
        return new CorrelationAndAuditFilter();
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "genesys.web", name = "problem-details-enabled", havingValue = "true", matchIfMissing = true)
    public GenesysProblemDetailAdvice genesysProblemDetailAdvice() {
        return new GenesysProblemDetailAdvice();
    }
}
