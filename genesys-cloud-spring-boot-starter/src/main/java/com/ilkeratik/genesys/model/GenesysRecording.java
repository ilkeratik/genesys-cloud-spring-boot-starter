package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysRecording(
        String id,
        String conversationId,
        String name,
        String startTime,
        String endTime,
        String media,
        String mediaSubtype,
        String fileState,
        String archiveDate,
        String deleteDate,
        List<Annotation> annotations
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Annotation(String id, String name, String type, String description) {}
}
