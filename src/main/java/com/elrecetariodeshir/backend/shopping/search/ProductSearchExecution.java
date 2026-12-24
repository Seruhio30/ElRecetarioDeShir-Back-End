package com.elrecetariodeshir.backend.shopping.search;

public record ProductSearchExecution(
        ProductSearchResult result,
        boolean fromCache) {
}
