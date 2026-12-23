package com.elrecetariodeshir.backend.shopping;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.elrecetariodeshir.backend.recipe.*;

class RecipeShoppingConsolidatorTests {

    private final RecipeShoppingCalculator calculator =
            new RecipeShoppingCalculator();

    private Recipe recipe() {
        var recipe = new Recipe(
                "consolidation-test",
                "Consolidation Test",
                null,
                RecipeCategory.NATIONAL,
                "CR",
                RecipeType.DESSERT,
                RecipeDifficulty.EASY,
                30,
                RecipeStatus.DRAFT);

        recipe.setYieldQuantity(new BigDecimal("4"));
        recipe.setYieldUnit(RecipeYieldUnit.SERVING);

        return recipe;
    }

    private void add(Recipe recipe, String name, String quantity,
            String maximum, RecipeIngredientUnit unit, String notes) {

        recipe.addIngredient(new RecipeIngredient(
                recipe.getIngredients().size(),
                name,
                quantity == null ? null : new BigDecimal(quantity),
                maximum == null ? null : new BigDecimal(maximum),
                unit,
                notes,
                name));
    }

    @Test
    void consolidatesRepeatedIngredientsAndPreservesDetails() {
        var recipe = recipe();

        add(recipe, "Natilla", "250", null, RecipeIngredientUnit.GRAM, null);
        add(recipe, " natilla ", "90", null, RecipeIngredientUnit.GRAM, null);

        var plan = calculator.calculate(recipe, 20, null);

        assertThat(plan.ingredients()).hasSize(2);
        assertThat(plan.consolidatedIngredients()).hasSize(1);

        var item = plan.consolidatedIngredients().getFirst();

        assertThat(item.requiredQuantity()).isEqualByComparingTo("1700");
        assertThat(item.sourcePositions()).containsExactly(0, 1);
        assertThat(item.requiredQuantityMax()).isNull();
    }

    @Test
    void consolidatesGramsAndKilograms() {
        var recipe = recipe();

        add(recipe, "Harina", "1", null, RecipeIngredientUnit.KILOGRAM, null);
        add(recipe, "Harina", "500", null, RecipeIngredientUnit.GRAM, null);

        var item = calculator.calculate(recipe, 4, null)
                .consolidatedIngredients().getFirst();

        assertThat(item.requiredUnit()).isEqualTo(RecipeIngredientUnit.GRAM);
        assertThat(item.requiredQuantity()).isEqualByComparingTo("1500");
    }

    @Test
    void consolidatesLitersAndMilliliters() {
        var recipe = recipe();

        add(recipe, "Leche", "1", null, RecipeIngredientUnit.LITER, null);
        add(recipe, "Leche", "250", null, RecipeIngredientUnit.MILLILITER, null);

        var plan = calculator.calculate(recipe, 4, null);

        assertThat(plan.consolidatedIngredients()).hasSize(1);
        assertThat(plan.consolidatedIngredients().getFirst().requiredQuantity())
                .isEqualByComparingTo("1250");
    }

    @Test
    void preservesQuantityRanges() {
        var recipe = recipe();

        add(recipe, "Queso", "200", "300", RecipeIngredientUnit.GRAM, null);
        add(recipe, "Queso", "100", null, RecipeIngredientUnit.GRAM, null);

        var item = calculator.calculate(recipe, 4, null)
                .consolidatedIngredients().getFirst();

        assertThat(item.requiredQuantity()).isEqualByComparingTo("300");
        assertThat(item.requiredQuantityMax()).isEqualByComparingTo("400");
    }

    @Test
    void keepsDifferentProductsSeparate() {
        var recipe = recipe();

        add(recipe, "Azúcar blanca", "100", null, RecipeIngredientUnit.GRAM, null);
        add(recipe, "Azúcar en polvo", "100", null, RecipeIngredientUnit.GRAM, null);

        assertThat(calculator.calculate(recipe, 4, null)
                .consolidatedIngredients()).hasSize(2);
    }

    @Test
    void keepsIncompatibleUnitsAndSpecificationsSeparate() {
        var recipe = recipe();

        add(recipe, "Harina", "100", null, RecipeIngredientUnit.GRAM, "Integral");
        add(recipe, "Harina", "200", null, RecipeIngredientUnit.GRAM, "Refinada");
        add(recipe, "Harina", "1", null, RecipeIngredientUnit.CUP, "Integral");

        assertThat(calculator.calculate(recipe, 4, null)
                .consolidatedIngredients()).hasSize(3);
    }

    @Test
    void keepsUnresolvedIngredientsSeparate() {
        var recipe = recipe();

        add(recipe, "Sal", null, null, RecipeIngredientUnit.GRAM, null);
        add(recipe, "Sal", null, null, RecipeIngredientUnit.GRAM, null);
        add(recipe, "Sal", "5", null, RecipeIngredientUnit.GRAM, null);

        var plan = calculator.calculate(recipe, 4, null);

        assertThat(plan.consolidatedIngredients()).hasSize(3);
        assertThat(plan.consolidatedIngredients().getFirst().warnings())
                .contains("QUANTITY_REVIEW_REQUIRED");

        assertThat(plan.status())
                .isEqualTo(RecipeShoppingPlan.Status.INGREDIENT_REVIEW_REQUIRED);
    }

    @Test
    void doesNotAssumePackageSizesAreIdentical() {
        var recipe = recipe();

        add(recipe, "Queso", "1", null, RecipeIngredientUnit.PACKAGE, null);
        add(recipe, "Queso", "2", null, RecipeIngredientUnit.PACKAGE, null);

        assertThat(calculator.calculate(recipe, 4, null)
                .consolidatedIngredients()).hasSize(2);
    }
}
