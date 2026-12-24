package com.elrecetariodeshir.backend.shopping.search;

import java.time.Instant;
import java.util.List;

import com.elrecetariodeshir.backend.shopping.price.CommercialProductOffer;

public record ProductSearchResult(
        List<CommercialProductOffer> offers,
        List<String> warnings,
        String providerResponseId,
        int webSearchCalls,
        long inputTokens,
        long outputTokens,
        Instant searchedAt) {

    public ProductSearchResult {
        offers = List.copyOf(offers);
        warnings = List.copyOf(warnings);
    }
}
