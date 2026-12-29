package com.ilkeratik.genesys.ratelimit;

import feign.InvocationContext;
import feign.Response;
import feign.ResponseInterceptor;

public class GenesysRateLimitResponseInterceptor implements ResponseInterceptor {

    private final GenesysRateLimitTracker rateLimitTracker;

    public GenesysRateLimitResponseInterceptor(GenesysRateLimitTracker rateLimitTracker) {
        this.rateLimitTracker = rateLimitTracker;
    }

    @Override
    public Object intercept(InvocationContext invocationContext, Chain chain) throws Exception {
        Response response = invocationContext.response();
        if (response != null && response.status() < 400) {
            rateLimitTracker.recordFromHeaders(response.headers(), response.status());
        }
        return chain.next(invocationContext);
    }
}
