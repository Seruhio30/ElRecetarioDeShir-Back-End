package com.elrecetariodeshir.backend.shopping;

import java.math.BigDecimal;
import java.util.List;

import com.elrecetariodeshir.backend.recipe.RecipeIngredientUnit;

public record RecipeShoppingPlan(
        Long recipeId,
        String recipeName,
        int people,
        BigDecimal baseServings,
        BigDecimal scaleFactor,
        String yieldDisplay,
        Status status,
        List<Ingredient> ingredients) {

    public enum Status {
        READY,
        BASE_SERVINGS_REQUIRED,
        INGREDIENT_REVIEW_REQUIRED
    }

    public record Ingredient(
            int position,
            String name,
            String displayText,
            BigDecimal originalQuantity,
            BigDecimal originalQuantityMax,
            RecipeIngredientUnit originalUnit,
            BigDecimal requiredQuantity,
            BigDecimal requiredQuantityMax,
            RecipeIngredientUnit requiredUnit,
            String notes,
            List<String> warnings) {
    }
}
