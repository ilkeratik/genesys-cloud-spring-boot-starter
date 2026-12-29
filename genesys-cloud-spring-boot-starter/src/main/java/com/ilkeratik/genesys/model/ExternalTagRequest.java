package com.ilkeratik.genesys.model;

import jakarta.validation.constraints.NotBlank;

public record ExternalTagRequest(@NotBlank String externalTag) {}
