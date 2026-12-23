package com.elrecetariodeshir.backend.shopping.price;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import com.elrecetariodeshir.backend.shopping.RecipeShoppingPlan.ConsolidatedIngredient;
import com.elrecetariodeshir.backend.shopping.price.ShoppingOfferComparison.RejectedOffer;

public final class ShoppingOfferComparator {

    private final ShoppingPriceCalculator calculator =
            new ShoppingPriceCalculator();

    private static final Comparator<ShoppingPriceCalculation>
            BY_PURCHASE_COST = Comparator
                    .comparing(ShoppingPriceCalculation::purchaseCostCrc)
                    .thenComparing(ShoppingPriceCalculation::consumedCostMaxCrc)
                    .thenComparing(ShoppingPriceCalculation::surplusQuantity)
                    .thenComparing(item -> item.offer().retailer())
                    .thenComparing(item -> item.offer().productName());

    private static final Comparator<ShoppingPriceCalculation>
            BY_CONSUMED_COST = Comparator
                    .comparing(ShoppingPriceCalculation::consumedCostMaxCrc)
                    .thenComparing(ShoppingPriceCalculation::purchaseCostCrc)
                    .thenComparing(ShoppingPriceCalculation::surplusQuantity)
                    .thenComparing(item -> item.offer().retailer())
                    .thenComparing(item -> item.offer().productName());

    public ShoppingOfferComparison compare(
            ConsolidatedIngredient ingredient,
            List<CommercialProductOffer> offers) {

        Objects.requireNonNull(ingredient, "Ingredient is required.");
        Objects.requireNonNull(offers, "Offers are required.");

        List<ShoppingPriceCalculation> comparable =
                new ArrayList<>();

        List<RejectedOffer> rejected =
                new ArrayList<>();

        for (CommercialProductOffer offer : offers) {
            try {
                comparable.add(calculator.calculate(ingredient, offer));
            } catch (IllegalArgumentException exception) {
                rejected.add(new RejectedOffer(
                        offer,
                        exception.getMessage()));
            }
        }

        comparable.sort(BY_PURCHASE_COST);

        ShoppingPriceCalculation bestPurchase = comparable.stream()
                .findFirst()
                .orElse(null);

        ShoppingPriceCalculation bestConsumed = comparable.stream()
                .min(BY_CONSUMED_COST)
                .orElse(null);

        return new ShoppingOfferComparison(
                ingredient.name(),
                comparable,
                rejected,
                bestPurchase,
                bestConsumed);
    }
}
