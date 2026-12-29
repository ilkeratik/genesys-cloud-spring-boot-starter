package com.ilkeratik.genesys.service;

import com.ilkeratik.genesys.cache.GenesysCacheNames;
import com.ilkeratik.genesys.client.GenesysExternalContactsClient;
import com.ilkeratik.genesys.model.GenesysContactNote;
import com.ilkeratik.genesys.model.GenesysExternalContact;
import com.ilkeratik.genesys.model.GenesysPage;
import org.springframework.cache.annotation.Cacheable;

public class GenesysExternalContactsService {

    private final GenesysExternalContactsClient contactsClient;
    private final GenesysResilientExecutor executor;

    public GenesysExternalContactsService(
            GenesysExternalContactsClient contactsClient,
            GenesysResilientExecutor executor
    ) {
        this.contactsClient = contactsClient;
        this.executor = executor;
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.CONTACTS,
            key = "'search:' + #pageNumber + ':' + #pageSize + ':' + (#query == null ? '' : #query.trim().toLowerCase())",
            sync = true
    )
    public GenesysPage<GenesysExternalContact> listContacts(int pageNumber, int pageSize, String query) {
        return executor.executeRead(() -> contactsClient.listContacts(pageNumber, pageSize, query));
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.CONTACTS,
            key = "'contact:' + #contactId",
            sync = true
    )
    public GenesysExternalContact getContact(String contactId) {
        return executor.executeRead(() -> contactsClient.getContact(contactId));
    }

    @Cacheable(
            cacheManager = GenesysCacheNames.CACHE_MANAGER,
            cacheNames = GenesysCacheNames.CONTACTS,
            key = "'notes:' + #contactId + ':' + #pageNumber + ':' + #pageSize",
            sync = true
    )
    public GenesysPage<GenesysContactNote> listContactNotes(String contactId, int pageNumber, int pageSize) {
        return executor.executeRead(() -> contactsClient.listContactNotes(contactId, pageNumber, pageSize));
    }
}
