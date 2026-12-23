package com.elrecetariodeshir.backend.shopping;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.elrecetariodeshir.backend.recipe.*;

class RecipeShoppingCalculatorTests {

    private final RecipeShoppingCalculator calculator =
            new RecipeShoppingCalculator();

    private Recipe recipe() {
        Recipe recipe = new Recipe(
                "shopping-test", "Shopping Test", null,
                RecipeCategory.INTERNATIONAL, "CR",
                RecipeType.MAIN_COURSE, RecipeDifficulty.EASY,
                30, RecipeStatus.DRAFT);

        recipe.setYieldQuantity(new BigDecimal("4"));
        recipe.setYieldUnit(RecipeYieldUnit.SERVING);
        return recipe;
    }

    private void ingredient(Recipe recipe, String name, String quantity,
            String maximum, RecipeIngredientUnit unit) {

        recipe.addIngredient(new RecipeIngredient(
                recipe.getIngredients().size(), name,
                quantity == null ? null : new BigDecimal(quantity),
                maximum == null ? null : new BigDecimal(maximum),
                unit, null, name));
    }

    @Test
    void scalesRecipeForTwentyPeople() {
        var recipe = recipe();
        ingredient(recipe, "Harina", "500", null, RecipeIngredientUnit.GRAM);

        var plan = calculator.calculate(recipe, 20, null);

        assertThat(plan.status()).isEqualTo(RecipeShoppingPlan.Status.READY);
        assertThat(plan.scaleFactor()).isEqualByComparingTo("5");
        assertThat(plan.ingredients().getFirst().requiredQuantity())
                .isEqualByComparingTo("2500");
    }

    @Test
    void convertsKilogramsAndScalesRange() {
        var recipe = recipe();
        ingredient(recipe, "Arroz", "0.5", "0.8", RecipeIngredientUnit.KILOGRAM);

        var item = calculator.calculate(recipe, 8, null)
                .ingredients().getFirst();

        assertThat(item.requiredUnit()).isEqualTo(RecipeIngredientUnit.GRAM);
        assertThat(item.requiredQuantity()).isEqualByComparingTo("1000");
        assertThat(item.requiredQuantityMax()).isEqualByComparingTo("1600");
    }

    @Test
    void convertsLitersToMilliliters() {
        var recipe = recipe();
        ingredient(recipe, "Leche", "0.25", null, RecipeIngredientUnit.LITER);

        var item = calculator.calculate(recipe, 8, null)
                .ingredients().getFirst();

        assertThat(item.requiredUnit()).isEqualTo(RecipeIngredientUnit.MILLILITER);
        assertThat(item.requiredQuantity()).isEqualByComparingTo("500");
    }

    @Test
    void doesNotAssumeUnitsEqualPeople() {
        var recipe = recipe();
        recipe.setYieldUnit(RecipeYieldUnit.UNIT);

        var plan = calculator.calculate(recipe, 20, null);

        assertThat(plan.status())
                .isEqualTo(RecipeShoppingPlan.Status.BASE_SERVINGS_REQUIRED);
        assertThat(plan.ingredients()).isEmpty();
    }

    @Test
    void usesExplicitlyConfirmedBaseServings() {
        var recipe = recipe();
        recipe.setYieldQuantity(null);
        recipe.setYieldMin(new BigDecimal("8"));
        recipe.setYieldMax(new BigDecimal("10"));

        ingredient(recipe, "Harina", "500", null, RecipeIngredientUnit.GRAM);

        var plan = calculator.calculate(recipe, 18, new BigDecimal("9"));

        assertThat(plan.baseServings()).isEqualByComparingTo("9");
        assertThat(plan.ingredients().getFirst().requiredQuantity())
                .isEqualByComparingTo("1000");
    }

    @Test
    void flagsMissingQuantitiesAndUnitsWithoutInventingThem() {
        var recipe = recipe();
        ingredient(recipe, "Sal", null, null, null);

        var plan = calculator.calculate(recipe, 8, null);

        assertThat(plan.status())
                .isEqualTo(RecipeShoppingPlan.Status.INGREDIENT_REVIEW_REQUIRED);

        var item = plan.ingredients().getFirst();

        assertThat(item.requiredQuantity()).isNull();
        assertThat(item.warnings()).contains(
                "QUANTITY_REVIEW_REQUIRED", "UNIT_REVIEW_REQUIRED");
    }

    @Test
    void flagsSubrecipesForReview() {
        var recipe = recipe();
        ingredient(recipe, "Salsa", "1", null, RecipeIngredientUnit.RECIPE);

        var item = calculator.calculate(recipe, 8, null)
                .ingredients().getFirst();

        assertThat(item.warnings()).contains("SUBRECIPE_REVIEW_REQUIRED");
        assertThat(item.requiredQuantity()).isNull();
    }

    @Test
    void rejectsInvalidPeopleAndBaseServings() {
        var recipe = recipe();

        assertThatThrownBy(() -> calculator.calculate(recipe, 0, null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> calculator.calculate(
                recipe, 20, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsInvalidManualBaseServings() {
        var recipe = recipe();

        for (String value : new String[]{"0.001", "1.5", "-1", "10001"}) {
            assertThatThrownBy(() -> calculator.calculate(
                    recipe, 20, new BigDecimal(value)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
