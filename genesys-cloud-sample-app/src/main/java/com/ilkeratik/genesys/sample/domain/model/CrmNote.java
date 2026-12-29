package com.ilkeratik.genesys.sample.domain.model;

public record CrmNote(
        String id,
        String crmId,
        String text,
        String author,
        String createdAt
) {}
