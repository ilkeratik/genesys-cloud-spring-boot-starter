package com.ilkeratik.genesys.sample.crm;

public record CrmNote(
        String id,
        String crmId,
        String text,
        String author,
        String createdAt
) {}
