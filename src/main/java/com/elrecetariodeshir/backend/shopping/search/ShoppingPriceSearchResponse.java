package com.elrecetariodeshir.backend.shopping.search;

import com.elrecetariodeshir.backend.shopping.RecipeShoppingPlan.ConsolidatedIngredient;
import com.elrecetariodeshir.backend.shopping.price.ShoppingOfferComparison;

public record ShoppingPriceSearchResponse(
        ConsolidatedIngredient ingredient,
        ProductSearchExecution search,
        ShoppingOfferComparison comparison) {
}
