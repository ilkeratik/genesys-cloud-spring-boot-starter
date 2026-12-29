package com.ilkeratik.genesys.client;

import com.ilkeratik.genesys.model.ExternalTagRequest;
import com.ilkeratik.genesys.model.GenesysConversation;
import com.ilkeratik.genesys.model.GenesysConversationSummaries;
import com.ilkeratik.genesys.model.GenesysRecording;
import com.ilkeratik.genesys.model.ParticipantAttributesRequest;
import java.util.List;
import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(
        name = "genesys-platform",
        contextId = "genesysConversationsClient",
        url = "${genesys.api-base-url:https://api.${genesys.region:mypurecloud.ie}}",
        configuration = GenesysPlatformFeignConfig.class
)
public interface GenesysConversationsClient {

    @GetMapping(value = "/api/v2/conversations/{conversationId}", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysConversation getConversation(@PathVariable("conversationId") String conversationId);

    @GetMapping(value = "/api/v2/conversations/{conversationId}/recordings", produces = MediaType.APPLICATION_JSON_VALUE)
    List<GenesysRecording> getRecordings(@PathVariable("conversationId") String conversationId);

    @GetMapping(value = "/api/v2/conversations/{conversationId}/summaries", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysConversationSummaries getSummaries(@PathVariable("conversationId") String conversationId);

    @PatchMapping(
            value = "/api/v2/conversations/{conversationId}/participants/{participantId}/attributes",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    Map<String, Object> updateParticipantAttributes(
            @PathVariable("conversationId") String conversationId,
            @PathVariable("participantId") String participantId,
            @RequestBody ParticipantAttributesRequest request
    );

    @PutMapping(
            value = "/api/v2/conversations/{conversationId}/tags",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    Map<String, Object> updateExternalTag(
            @PathVariable("conversationId") String conversationId,
            @RequestBody ExternalTagRequest request
    );
}
