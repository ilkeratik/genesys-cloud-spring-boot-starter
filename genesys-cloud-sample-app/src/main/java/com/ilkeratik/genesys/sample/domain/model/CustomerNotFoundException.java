package com.ilkeratik.genesys.sample.domain.model;

public class CustomerNotFoundException extends RuntimeException {

    private final String crmId;

    public CustomerNotFoundException(String crmId) {
        super("Customer not found in external CRM: " + crmId);
        this.crmId = crmId;
    }

    public String getCrmId() {
        return crmId;
    }
}
