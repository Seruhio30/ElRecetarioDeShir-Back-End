package com.elrecetariodeshir.backend.shopping.search;

import java.math.BigDecimal;

import com.elrecetariodeshir.backend.recipe.RecipeIngredientUnit;

public record ProductSearchQuery(
        String ingredientName,
        String notes,
        BigDecimal requiredQuantity,
        RecipeIngredientUnit requiredUnit) {

    public ProductSearchQuery {
        if (ingredientName == null || ingredientName.isBlank()
                || ingredientName.length() > 300) {
            throw new IllegalArgumentException(
                    "Valid ingredient name is required.");
        }

        if (notes != null && notes.length() > 500) {
            throw new IllegalArgumentException(
                    "Ingredient notes are too long.");
        }

        if (requiredQuantity == null
                || requiredQuantity.signum() <= 0
                || requiredUnit == null) {
            throw new IllegalArgumentException(
                    "Valid ingredient quantity and unit are required.");
        }
    }
}
