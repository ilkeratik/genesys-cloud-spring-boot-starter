package com.ilkeratik.genesys.config;

import java.util.Arrays;
import java.util.Optional;

/**
 * Official Genesys Cloud regional domains.
 *
 * @see <a href="https://help.mypurecloud.com/articles/required-genesys-cloud-domains/">Required Genesys Cloud domains</a>
 */
public enum GenesysRegion {

    US_EAST_1("mypurecloud.com"),
    US_EAST_2_FEDRAMP("use2.us-gov-pure.cloud"),
    US_WEST_2("usw2.pure.cloud"),
    CA_CENTRAL_1("cac1.pure.cloud"),
    MX_CENTRAL_1("mxc1.pure.cloud"),
    SA_EAST_1("sae1.pure.cloud"),
    EU_WEST_1("mypurecloud.ie"),
    EU_CENTRAL_1("mypurecloud.de"),
    EU_WEST_2("euw2.pure.cloud"),
    EU_CENTRAL_2("euc2.pure.cloud"),
    ME_CENTRAL_1("mec1.pure.cloud"),
    AP_SOUTH_1("aps1.pure.cloud"),
    AP_SOUTHEAST_1("apse1.pure.cloud"),
    AP_SOUTHEAST_2("mypurecloud.com.au"),
    AP_NORTHEAST_1("mypurecloud.jp"),
    AP_NORTHEAST_2("apne2.pure.cloud"),
    AP_NORTHEAST_3("apne3.pure.cloud");

    private final String domain;

    GenesysRegion(String domain) {
        this.domain = domain;
    }

    public String domain() {
        return domain;
    }

    public String apiBaseUrl() {
        return "https://api." + domain;
    }

    public String authBaseUrl() {
        return "https://login." + domain;
    }

    public static Optional<GenesysRegion> fromDomain(String domain) {
        if (domain == null || domain.isBlank()) {
            return Optional.empty();
        }
        String normalized = domain.trim().toLowerCase();
        return Arrays.stream(values())
                .filter(region -> region.domain.equals(normalized))
                .findFirst();
    }
}
