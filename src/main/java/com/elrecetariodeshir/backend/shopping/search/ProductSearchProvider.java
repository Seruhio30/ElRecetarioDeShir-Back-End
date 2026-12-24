package com.elrecetariodeshir.backend.shopping.search;

public interface ProductSearchProvider {

    ProductSearchResult search(ProductSearchQuery query);
}
