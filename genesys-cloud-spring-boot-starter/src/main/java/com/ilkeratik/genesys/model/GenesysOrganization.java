package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysOrganization(
        String id,
        String name,
        String defaultLanguage,
        String defaultCountryCode,
        String thirdPartyOrgName,
        String domain,
        String state,
        String productPlatform
) {}
