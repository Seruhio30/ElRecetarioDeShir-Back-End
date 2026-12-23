package com.elrecetariodeshir.backend.shopping.price;

import java.util.List;

public record ShoppingOfferComparison(
        String ingredientName,
        List<ShoppingPriceCalculation> comparableOffers,
        List<RejectedOffer> rejectedOffers,
        ShoppingPriceCalculation bestPurchaseOffer,
        ShoppingPriceCalculation bestConsumedCostOffer) {

    public ShoppingOfferComparison {
        comparableOffers = List.copyOf(comparableOffers);
        rejectedOffers = List.copyOf(rejectedOffers);
    }

    public record RejectedOffer(
            CommercialProductOffer offer,
            String reason) {
    }
}
