package com.elrecetariodeshir.backend.shopping.price;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.URI;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.elrecetariodeshir.backend.recipe.RecipeIngredientUnit;
import com.elrecetariodeshir.backend.shopping.RecipeShoppingPlan.ConsolidatedIngredient;

class ShoppingPriceCalculatorTests {

    private final ShoppingPriceCalculator calculator =
            new ShoppingPriceCalculator();

    private ConsolidatedIngredient ingredient(
            String quantity, String maximum, RecipeIngredientUnit unit) {

        return new ConsolidatedIngredient(
                "Ingrediente de prueba",
                new BigDecimal(quantity),
                maximum == null ? null : new BigDecimal(maximum),
                unit,
                null,
                List.of(0),
                List.of());
    }

    private CommercialProductOffer offer(
            String quantity, RecipeIngredientUnit unit, String price) {

        return new CommercialProductOffer(
                "Comercio de prueba",
                "Producto de prueba",
                new BigDecimal(quantity),
                unit,
                new BigDecimal(price),
                URI.create("https://example.com/product"),
                Instant.parse("2026-12-23T12:00:00Z"));
    }

    @Test
    void calculatesPurchaseAndConsumedCostSeparately() {
        var result = calculator.calculate(
                ingredient("2500", null, RecipeIngredientUnit.GRAM),
                offer("1", RecipeIngredientUnit.KILOGRAM, "900"));

        assertThat(result.packagesToBuy()).isEqualTo(BigInteger.valueOf(3));
        assertThat(result.purchasedQuantity()).isEqualByComparingTo("3000");
        assertThat(result.surplusQuantity()).isEqualByComparingTo("500");
        assertThat(result.purchaseCostCrc()).isEqualByComparingTo("2700");
        assertThat(result.consumedCostCrc()).isEqualByComparingTo("2250");
    }

    @Test
    void doesNotBuyExtraPackageWhenQuantityMatchesExactly() {
        var result = calculator.calculate(
                ingredient("2000", null, RecipeIngredientUnit.GRAM),
                offer("1", RecipeIngredientUnit.KILOGRAM, "900"));

        assertThat(result.packagesToBuy()).isEqualTo(BigInteger.valueOf(2));
        assertThat(result.surplusQuantity()).isEqualByComparingTo("0");
        assertThat(result.purchaseCostCrc()).isEqualByComparingTo("1800");
    }

    @Test
    void buysCompletePackageForSmallRequiredQuantity() {
        var result = calculator.calculate(
                ingredient("15", null, RecipeIngredientUnit.GRAM),
                offer("100", RecipeIngredientUnit.GRAM, "750"));

        assertThat(result.packagesToBuy()).isEqualTo(BigInteger.ONE);
        assertThat(result.purchaseCostCrc()).isEqualByComparingTo("750");
        assertThat(result.consumedCostCrc()).isEqualByComparingTo("112.50");
        assertThat(result.surplusQuantity()).isEqualByComparingTo("85");
    }

    @Test
    void buysEnoughForMaximumRequiredQuantity() {
        var result = calculator.calculate(
                ingredient("300", "600", RecipeIngredientUnit.GRAM),
                offer("500", RecipeIngredientUnit.GRAM, "1000"));

        assertThat(result.packagesToBuy()).isEqualTo(BigInteger.valueOf(2));
        assertThat(result.purchaseCostCrc()).isEqualByComparingTo("2000");
        assertThat(result.consumedCostCrc()).isEqualByComparingTo("600");
        assertThat(result.consumedCostMaxCrc()).isEqualByComparingTo("1200");
        assertThat(result.surplusQuantity()).isEqualByComparingTo("400");
    }

    @Test
    void convertsLitersAndMilliliters() {
        var result = calculator.calculate(
                ingredient("1250", null, RecipeIngredientUnit.MILLILITER),
                offer("1", RecipeIngredientUnit.LITER, "1000"));

        assertThat(result.packagesToBuy()).isEqualTo(BigInteger.valueOf(2));
        assertThat(result.purchaseCostCrc()).isEqualByComparingTo("2000");
        assertThat(result.consumedCostCrc()).isEqualByComparingTo("1250");
    }

    @Test
    void calculatesProductsSoldByUnits() {
        var result = calculator.calculate(
                ingredient("10", null, RecipeIngredientUnit.UNIT),
                offer("12", RecipeIngredientUnit.UNIT, "1800"));

        assertThat(result.packagesToBuy()).isEqualTo(BigInteger.ONE);
        assertThat(result.purchaseCostCrc()).isEqualByComparingTo("1800");
        assertThat(result.consumedCostCrc()).isEqualByComparingTo("1500");
        assertThat(result.surplusQuantity()).isEqualByComparingTo("2");
    }

    @Test
    void rejectsIncompatibleUnits() {
        assertThatThrownBy(() -> calculator.calculate(
                ingredient("500", null, RecipeIngredientUnit.GRAM),
                offer("1", RecipeIngredientUnit.LITER, "900")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void doesNotInventCupToWeightConversion() {
        assertThatThrownBy(() -> calculator.calculate(
                ingredient("2", null, RecipeIngredientUnit.CUP),
                offer("500", RecipeIngredientUnit.GRAM, "900")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsUnresolvedIngredients() {
        var unresolved = new ConsolidatedIngredient(
                "Sal",
                null,
                null,
                RecipeIngredientUnit.GRAM,
                null,
                List.of(0),
                List.of("QUANTITY_REVIEW_REQUIRED"));

        assertThatThrownBy(() -> calculator.calculate(
                unresolved,
                offer("500", RecipeIngredientUnit.GRAM, "300")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsInvalidCommercialPrice() {
        assertThatThrownBy(() -> offer(
                "1", RecipeIngredientUnit.KILOGRAM, "0"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
