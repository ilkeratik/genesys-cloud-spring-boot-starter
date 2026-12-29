package com.ilkeratik.genesys.sample.crm;

import java.util.List;
import java.util.Optional;

/**
 * Port for reading customer profiles and notes from an external CRM by opaque CRM ID.
 * Keeps customer PII outside Genesys Cloud for EU/GDPR-regulated organizations.
 */
public interface ExternalCrmProvider {

    List<CrmCustomer> searchCustomers(String query);

    Optional<CrmCustomer> findByCrmId(String crmId);

    List<CrmNote> findNotesByCrmId(String crmId);
}
