package com.ilkeratik.genesys.client;

import com.ilkeratik.genesys.model.GenesysContactNote;
import com.ilkeratik.genesys.model.GenesysExternalContact;
import com.ilkeratik.genesys.model.GenesysPage;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(
        name = "genesys-platform",
        contextId = "genesysExternalContactsClient",
        url = "${genesys.api-base-url:https://api.${genesys.region:mypurecloud.ie}}",
        configuration = GenesysPlatformFeignConfig.class
)
public interface GenesysExternalContactsClient {

    @GetMapping(value = "/api/v2/externalcontacts/contacts", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysPage<GenesysExternalContact> listContacts(
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("pageSize") int pageSize,
            @RequestParam(value = "q", required = false) String query
    );

    @GetMapping(value = "/api/v2/externalcontacts/contacts/{contactId}", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysExternalContact getContact(@PathVariable("contactId") String contactId);

    @GetMapping(value = "/api/v2/externalcontacts/contacts/{contactId}/notes", produces = MediaType.APPLICATION_JSON_VALUE)
    GenesysPage<GenesysContactNote> listContactNotes(
            @PathVariable("contactId") String contactId,
            @RequestParam("pageNumber") int pageNumber,
            @RequestParam("pageSize") int pageSize
    );
}
