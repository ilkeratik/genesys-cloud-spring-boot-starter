package com.ilkeratik.genesys.sample.domain.port;

import com.ilkeratik.genesys.sample.domain.model.CrmCustomer;
import com.ilkeratik.genesys.sample.domain.model.CrmNote;
import java.util.List;
import java.util.Optional;

/**
 * Outbound port for reading customer profiles and notes from an external CRM by opaque CRM ID.
 */
public interface ExternalCrmPort {

    List<CrmCustomer> searchCustomers(String query);

    Optional<CrmCustomer> findByCrmId(String crmId);

    List<CrmNote> findNotesByCrmId(String crmId);

    CrmNote addNote(String crmId, String text, String author);
}
