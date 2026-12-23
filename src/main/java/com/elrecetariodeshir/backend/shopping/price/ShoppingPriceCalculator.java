package com.elrecetariodeshir.backend.shopping.price;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.elrecetariodeshir.backend.recipe.RecipeIngredientUnit;
import com.elrecetariodeshir.backend.shopping.RecipeShoppingPlan.ConsolidatedIngredient;

public final class ShoppingPriceCalculator {

    private static final BigDecimal THOUSAND =
            BigDecimal.valueOf(1000);

    public ShoppingPriceCalculation calculate(
            ConsolidatedIngredient ingredient,
            CommercialProductOffer offer) {

        if (ingredient == null || offer == null
                || !ingredient.warnings().isEmpty()
                || ingredient.requiredQuantity() == null
                || ingredient.requiredQuantity().signum() <= 0) {
            throw new IllegalArgumentException(
                    "Ingredient requires review before pricing.");
        }

        Amount required = normalize(
                ingredient.requiredQuantity(),
                ingredient.requiredUnit());

        Amount packageSize = normalize(
                offer.packageQuantity(),
                offer.packageUnit());

        if (required.unit() != packageSize.unit()) {
            throw new IllegalArgumentException(
                    "Ingredient and product units are incompatible.");
        }

        BigDecimal maximum = ingredient.requiredQuantityMax() == null
                ? required.quantity()
                : normalize(
                        ingredient.requiredQuantityMax(),
                        ingredient.requiredUnit()).quantity();

        if (maximum.compareTo(required.quantity()) < 0) {
            throw new IllegalArgumentException(
                    "Invalid ingredient quantity range.");
        }

        BigDecimal packages = maximum.divide(
                packageSize.quantity(),
                0,
                RoundingMode.CEILING);

        BigDecimal purchased = packages.multiply(
                packageSize.quantity());

        BigDecimal purchaseCost = packages
                .multiply(offer.priceCrc())
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal consumedCost = costForQuantity(
                required.quantity(),
                packageSize.quantity(),
                offer.priceCrc());

        BigDecimal consumedCostMax = costForQuantity(
                maximum,
                packageSize.quantity(),
                offer.priceCrc());

        return new ShoppingPriceCalculation(
                ingredient.name(),
                offer,
                required.quantity(),
                ingredient.requiredQuantityMax() == null ? null : maximum,
                required.unit(),
                packageSize.quantity(),
                packages.toBigIntegerExact(),
                purchased,
                purchased.subtract(maximum),
                purchaseCost,
                consumedCost,
                consumedCostMax);
    }

    private BigDecimal costForQuantity(
            BigDecimal quantity,
            BigDecimal packageQuantity,
            BigDecimal packagePrice) {

        return quantity.multiply(packagePrice)
                .divide(packageQuantity, 2, RoundingMode.HALF_UP);
    }

    private Amount normalize(
            BigDecimal quantity,
            RecipeIngredientUnit unit) {

        if (quantity == null || quantity.signum() <= 0 || unit == null) {
            throw new IllegalArgumentException(
                    "A positive quantity and unit are required.");
        }

        return switch (unit) {
            case KILOGRAM -> new Amount(
                    quantity.multiply(THOUSAND),
                    RecipeIngredientUnit.GRAM);

            case LITER -> new Amount(
                    quantity.multiply(THOUSAND),
                    RecipeIngredientUnit.MILLILITER);

            case GRAM, MILLILITER, UNIT ->
                    new Amount(quantity, unit);

            default -> throw new IllegalArgumentException(
                    "Unit requires commercial conversion review: " + unit);
        };
    }

    private record Amount(
            BigDecimal quantity,
            RecipeIngredientUnit unit) {
    }
}
