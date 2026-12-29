package com.ilkeratik.genesys.sample.domain.model;

import java.util.List;

public record CustomerProfile(
        CrmCustomer customer,
        List<CrmNote> notes
) {}
