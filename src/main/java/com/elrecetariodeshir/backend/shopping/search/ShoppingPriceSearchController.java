package com.elrecetariodeshir.backend.shopping.search;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/recipes")
public class ShoppingPriceSearchController {

    private final ShoppingPriceSearchService service;

    public ShoppingPriceSearchController(
            ShoppingPriceSearchService service) {
        this.service = service;
    }

    @PostMapping("/{id}/shopping-price-search")
    public ShoppingPriceSearchResponse search(
            @PathVariable("id") Long id,
            @Valid @RequestBody ShoppingPriceSearchRequest request) {

        return service.search(id, request);
    }
}
