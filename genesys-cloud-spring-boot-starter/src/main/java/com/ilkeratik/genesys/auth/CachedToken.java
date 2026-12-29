package com.ilkeratik.genesys.auth;

import java.time.Instant;

public record CachedToken(String value, Instant expiresAt) {}
