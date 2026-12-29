package com.ilkeratik.genesys.client;

import com.ilkeratik.genesys.model.ConversationDetailsQueryRequest;
import com.ilkeratik.genesys.model.ConversationDetailsQueryResponse;
import com.ilkeratik.genesys.model.QueueObservationQueryRequest;
import com.ilkeratik.genesys.model.QueueObservationQueryResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(
        name = "genesys-platform",
        contextId = "genesysAnalyticsClient",
        url = "${genesys.api-base-url:https://api.${genesys.region:mypurecloud.ie}}",
        configuration = GenesysPlatformFeignConfig.class
)
public interface GenesysAnalyticsClient {

    @PostMapping(
            value = "/api/v2/analytics/conversations/details/query",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    ConversationDetailsQueryResponse queryConversationDetails(@RequestBody ConversationDetailsQueryRequest request);

    @PostMapping(
            value = "/api/v2/analytics/queues/observations/query",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    QueueObservationQueryResponse queryQueueObservations(@RequestBody QueueObservationQueryRequest request);
}
