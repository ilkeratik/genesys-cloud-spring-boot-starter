package com.ilkeratik.genesys.service;

import com.ilkeratik.genesys.client.GenesysExternalContactsClient;
import com.ilkeratik.genesys.model.GenesysContactNote;
import com.ilkeratik.genesys.model.GenesysExternalContact;
import com.ilkeratik.genesys.model.GenesysPage;

/**
 * Uncached resilient gateway for Genesys Cloud External Contacts APIs (optional for non-EU orgs).
 * Caching policy belongs in the consuming application layer.
 */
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

    public GenesysPage<GenesysExternalContact> listContacts(int pageNumber, int pageSize, String query) {
        return executor.executeRead(() -> contactsClient.listContacts(pageNumber, pageSize, query));
    }

    public GenesysExternalContact getContact(String contactId) {
        return executor.executeRead(() -> contactsClient.getContact(contactId));
    }

    public GenesysPage<GenesysContactNote> listContactNotes(String contactId, int pageNumber, int pageSize) {
        return executor.executeRead(() -> contactsClient.listContactNotes(contactId, pageNumber, pageSize));
    }
}
