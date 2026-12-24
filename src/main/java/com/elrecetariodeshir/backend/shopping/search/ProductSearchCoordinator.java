package com.elrecetariodeshir.backend.shopping.search;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class ProductSearchCoordinator {

    private static final ZoneId MARKET_ZONE =
            ZoneId.of("America/Costa_Rica");

    private final ProductSearchCache cache;
    private final ProductSearchQuotaService quota;
    private final ObjectProvider<ProductSearchProvider> providers;
    private final OpenAiProductSearchProperties properties;
    private final ProductSearchLimitsProperties limits;
    private final Clock clock;

    @Autowired
    public ProductSearchCoordinator(
            ProductSearchCache cache,
            ProductSearchQuotaService quota,
            ObjectProvider<ProductSearchProvider> providers,
            OpenAiProductSearchProperties properties,
            ProductSearchLimitsProperties limits) {

        this(cache, quota, providers, properties, limits, Clock.systemUTC());
    }

    ProductSearchCoordinator(
            ProductSearchCache cache,
            ProductSearchQuotaService quota,
            ObjectProvider<ProductSearchProvider> providers,
            OpenAiProductSearchProperties properties,
            ProductSearchLimitsProperties limits,
            Clock clock) {

        this.cache = cache;
        this.quota = quota;
        this.providers = providers;
        this.properties = properties;
        this.limits = limits;
        this.clock = clock;
    }

    public synchronized ProductSearchExecution search(
            ProductSearchQuery query) {

        validateCommercialUnit(query);

        Instant now = clock.instant();

        String key = cache.key(query, properties.model());

        var cached = cache.find(key, now);

        if (cached.isPresent()) {
            return new ProductSearchExecution(
                    cached.get(),
                    true);
        }

        ProductSearchProvider provider = providers.getIfAvailable();

        if (!properties.enabled() || provider == null) {
            throw new ProductSearchException(
                    ProductSearchException.Code.DISABLED,
                    "Product search is disabled and no cached result exists.");
        }

        quota.reserve(LocalDate.ofInstant(now, MARKET_ZONE));

        ProductSearchResult result = provider.search(query);

        int cacheHours = result.offers().isEmpty()
                ? 1
                : limits.cacheHours();

        cache.save(
                key,
                result,
                result.searchedAt().plus(cacheHours, ChronoUnit.HOURS));

        return new ProductSearchExecution(result, false);
    }

    private void validateCommercialUnit(ProductSearchQuery query) {
        switch (query.requiredUnit()) {
            case GRAM, KILOGRAM, MILLILITER, LITER, UNIT -> {
            }
            default -> throw new ProductSearchException(
                    ProductSearchException.Code.REVIEW_REQUIRED,
                    "Ingredient unit requires commercial conversion review.");
        }
    }
}
