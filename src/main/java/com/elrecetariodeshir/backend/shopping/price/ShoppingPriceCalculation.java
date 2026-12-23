package com.elrecetariodeshir.backend.shopping.price;

import java.math.BigDecimal;
import java.math.BigInteger;

import com.elrecetariodeshir.backend.recipe.RecipeIngredientUnit;

public record ShoppingPriceCalculation(
        String ingredientName,
        CommercialProductOffer offer,
        BigDecimal requiredQuantity,
        BigDecimal requiredQuantityMax,
        RecipeIngredientUnit unit,
        BigDecimal normalizedPackageQuantity,
        BigInteger packagesToBuy,
        BigDecimal purchasedQuantity,
        BigDecimal surplusQuantity,
        BigDecimal purchaseCostCrc,
        BigDecimal consumedCostCrc,
        BigDecimal consumedCostMaxCrc) {
}
