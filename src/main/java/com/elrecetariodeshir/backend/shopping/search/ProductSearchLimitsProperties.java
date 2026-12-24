package com.elrecetariodeshir.backend.shopping.search;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.shopping.search")
public record ProductSearchLimitsProperties(
        int maxDailyRequests,
        int maxMonthlyRequests,
        int cacheHours) {

    public ProductSearchLimitsProperties {
        if (maxDailyRequests < 0 || maxDailyRequests > 100
                || maxMonthlyRequests < 0 || maxMonthlyRequests > 2000
                || maxDailyRequests > maxMonthlyRequests) {
            throw new IllegalArgumentException(
                    "Invalid product search request limits.");
        }

        if (cacheHours < 1 || cacheHours > 168) {
            throw new IllegalArgumentException(
                    "Invalid product search cache duration.");
        }
    }
}
