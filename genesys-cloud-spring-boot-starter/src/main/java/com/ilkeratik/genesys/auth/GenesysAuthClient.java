package com.ilkeratik.genesys.auth;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(
        name = "genesys-auth",
        contextId = "genesysAuthClient",
        url = "${genesys.auth-base-url:https://login.${genesys.region:mypurecloud.ie}}",
        configuration = GenesysAuthFeignConfig.class
)
public interface GenesysAuthClient {

    @PostMapping(
            value = "/oauth/token",
            consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    GenesysTokenResponse fetchToken(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String basicAuthHeader,
            @RequestBody String formBody
    );
}
