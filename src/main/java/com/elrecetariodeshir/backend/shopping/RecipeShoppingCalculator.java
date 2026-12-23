package com.elrecetariodeshir.backend.shopping;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.elrecetariodeshir.backend.recipe.Recipe;
import com.elrecetariodeshir.backend.recipe.RecipeIngredient;
import com.elrecetariodeshir.backend.recipe.RecipeIngredientUnit;
import com.elrecetariodeshir.backend.recipe.RecipeYieldUnit;

public final class RecipeShoppingCalculator {

    public RecipeShoppingPlan calculate(
            Recipe recipe, int people, BigDecimal confirmedBaseServings) {

        if (people < 1 || people > 10000) {
            throw new IllegalArgumentException("People must be between 1 and 10000.");
        }

        BigDecimal base = resolveBase(recipe, confirmedBaseServings);

        if (base == null) {
            return new RecipeShoppingPlan(
                    recipe.getId(), recipe.getName(), people,
                    null, null, recipe.getYieldDisplay(),
                    RecipeShoppingPlan.Status.BASE_SERVINGS_REQUIRED, List.of(), List.of());
        }

        BigDecimal target = BigDecimal.valueOf(people);
        BigDecimal factor = target.divide(base, 9, RoundingMode.HALF_UP)
                .stripTrailingZeros();

        var ingredients = recipe.getIngredients().stream()
                .sorted(Comparator.comparingInt(RecipeIngredient::getPosition))
                .map(item -> calculateIngredient(item, target, base))
                .toList();

        boolean review = ingredients.isEmpty() || ingredients.stream()
                .anyMatch(item -> !item.warnings().isEmpty());

        return new RecipeShoppingPlan(
                recipe.getId(), recipe.getName(), people,
                base, factor, recipe.getYieldDisplay(),
                review
                        ? RecipeShoppingPlan.Status.INGREDIENT_REVIEW_REQUIRED
                        : RecipeShoppingPlan.Status.READY,
                ingredients,
                RecipeShoppingConsolidator.consolidate(ingredients));
    }

    private BigDecimal resolveBase(Recipe recipe, BigDecimal confirmed) {
        if (confirmed != null) {
            if (confirmed.compareTo(BigDecimal.ONE) < 0
                    || confirmed.compareTo(BigDecimal.valueOf(10000)) > 0
                    || confirmed.stripTrailingZeros().scale() > 0) {
                throw new IllegalArgumentException(
                        "Confirmed base servings must be a whole number between 1 and 10000.");
            }
            return confirmed;
        }

        BigDecimal quantity = recipe.getYieldQuantity();

        if (recipe.getYieldUnit() == RecipeYieldUnit.SERVING
                && quantity != null && quantity.signum() > 0
                && recipe.getYieldMin() == null && recipe.getYieldMax() == null) {
            return quantity;
        }

        return null;
    }

    private RecipeShoppingPlan.Ingredient calculateIngredient(
            RecipeIngredient item, BigDecimal target, BigDecimal base) {

        List<String> warnings = new ArrayList<>();

        BigDecimal quantity = item.getQuantity();
        BigDecimal maximum = item.getQuantityMax();
        RecipeIngredientUnit unit = item.getUnit();

        if (item.getIngredientName() == null || item.getIngredientName().isBlank()) {
            warnings.add("INGREDIENT_NAME_REQUIRED");
        }

        if (quantity == null || quantity.signum() <= 0) {
            warnings.add("QUANTITY_REVIEW_REQUIRED");
        }

        if (maximum != null && (quantity == null
                || maximum.compareTo(quantity) < 0)) {
            warnings.add("INVALID_QUANTITY_RANGE");
        }

        if (unit == null || unit == RecipeIngredientUnit.OTHER) {
            warnings.add("UNIT_REVIEW_REQUIRED");
        }

        if (unit == RecipeIngredientUnit.RECIPE) {
            warnings.add("SUBRECIPE_REVIEW_REQUIRED");
        }

        BigDecimal required = null;
        BigDecimal requiredMax = null;
        RecipeIngredientUnit requiredUnit = unit;

        if (warnings.isEmpty()) {
            BigDecimal conversion = BigDecimal.ONE;

            if (unit == RecipeIngredientUnit.KILOGRAM) {
                conversion = BigDecimal.valueOf(1000);
                requiredUnit = RecipeIngredientUnit.GRAM;
            } else if (unit == RecipeIngredientUnit.LITER) {
                conversion = BigDecimal.valueOf(1000);
                requiredUnit = RecipeIngredientUnit.MILLILITER;
            }

            required = scale(quantity.multiply(conversion), target, base);

            if (maximum != null) {
                requiredMax = scale(maximum.multiply(conversion), target, base);
            }

            if (required.signum() == 0) {
                warnings.add("CALCULATION_PRECISION_REVIEW_REQUIRED");
            }
        }

        return new RecipeShoppingPlan.Ingredient(
                item.getPosition(), item.getIngredientName(),
                item.getDisplayText(), quantity, maximum, unit,
                required, requiredMax, requiredUnit, item.getNotes(),
                List.copyOf(warnings));
    }

    private BigDecimal scale(BigDecimal quantity, BigDecimal target, BigDecimal base) {
        return quantity.multiply(target)
                .divide(base, 6, RoundingMode.HALF_UP)
                .stripTrailingZeros();
    }
}
