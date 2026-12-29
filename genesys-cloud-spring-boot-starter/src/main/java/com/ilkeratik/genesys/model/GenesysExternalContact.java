package com.ilkeratik.genesys.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenesysExternalContact(
        String id,
        String firstName,
        String lastName,
        String middleName,
        String title,
        String workEmail,
        String personalEmail,
        PhoneNumber workPhone,
        PhoneNumber cellPhone,
        ExternalOrganizationRef externalOrganization,
        String modifyDate,
        String createDate,
        Map<String, Object> customFields
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PhoneNumber(String display, String e164) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ExternalOrganizationRef(String id, String name) {}
}
