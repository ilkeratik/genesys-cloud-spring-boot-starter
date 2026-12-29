package com.ilkeratik.genesys.model;

import jakarta.validation.constraints.NotEmpty;
import java.util.Map;

public record ParticipantAttributesRequest(
        @NotEmpty(message = "attributes must not be empty")
        Map<String, String> attributes
) {}
