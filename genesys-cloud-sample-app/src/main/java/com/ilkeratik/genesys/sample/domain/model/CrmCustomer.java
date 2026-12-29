package com.ilkeratik.genesys.sample.domain.model;

public record CrmCustomer(
        String crmId,
        String firstName,
        String lastName,
        String title,
        String organization,
        String email,
        String phone,
        String tier,
        String region,
        String accountCode,
        String preferredChannel,
        String verificationStatus,
        String verificationMethod,
        String updatedAt
) {}
