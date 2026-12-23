package com.elrecetariodeshir.backend.shopping.price;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.elrecetariodeshir.backend.recipe.RecipeIngredientUnit;
import com.elrecetariodeshir.backend.shopping.RecipeShoppingPlan.ConsolidatedIngredient;

class ShoppingOfferComparatorTests {

    private final ShoppingOfferComparator comparator =
            new ShoppingOfferComparator();

    private ConsolidatedIngredient ingredient() {
        return new ConsolidatedIngredient(
                "Harina",
                new BigDecimal("2500"),
                null,
                RecipeIngredientUnit.GRAM,
                null,
                List.of(0),
                List.of());
    }

    private CommercialProductOffer offer(
            String retailer,
            String quantity,
            RecipeIngredientUnit unit,
            String price) {

        return new CommercialProductOffer(
                retailer,
                "Harina de prueba",
                new BigDecimal(quantity),
                unit,
                new BigDecimal(price),
                URI.create("https://example.com/product"),
                Instant.parse("2026-12-23T12:00:00Z"));
    }

    @Test
    void identifiesDifferentBestOffersForPurchaseAndConsumption() {
        var large = offer(
                "Comercio A", "1", RecipeIngredientUnit.KILOGRAM, "900");

        var small = offer(
                "Comercio B", "500", RecipeIngredientUnit.GRAM, "500");

        var result = comparator.compare(
                ingredient(), List.of(large, small));

        assertThat(result.bestPurchaseOffer().offer()).isEqualTo(small);
        assertThat(result.bestPurchaseOffer().purchaseCostCrc())
                .isEqualByComparingTo("2500");

        assertThat(result.bestConsumedCostOffer().offer()).isEqualTo(large);
        assertThat(result.bestConsumedCostOffer().consumedCostCrc())
                .isEqualByComparingTo("2250");
    }

    @Test
    void sortsComparableOffersByPurchaseCost() {
        var expensive = offer(
                "Comercio A", "1", RecipeIngredientUnit.KILOGRAM, "1000");

        var affordable = offer(
                "Comercio B", "1", RecipeIngredientUnit.KILOGRAM, "800");

        var result = comparator.compare(
                ingredient(), List.of(expensive, affordable));

        assertThat(result.comparableOffers())
                .extracting(ShoppingPriceCalculation::offer)
                .containsExactly(affordable, expensive);
    }

    @Test
    void rejectsIncompatibleOfferWithoutLosingValidAlternatives() {
        var invalid = offer(
                "Comercio A", "1", RecipeIngredientUnit.LITER, "600");

        var valid = offer(
                "Comercio B", "1", RecipeIngredientUnit.KILOGRAM, "900");

        var result = comparator.compare(
                ingredient(), List.of(invalid, valid));

        assertThat(result.comparableOffers()).hasSize(1);
        assertThat(result.rejectedOffers()).hasSize(1);
        assertThat(result.rejectedOffers().getFirst().offer())
                .isEqualTo(invalid);
        assertThat(result.bestPurchaseOffer().offer()).isEqualTo(valid);
    }

    @Test
    void returnsNoRecommendationWhenOffersAreUnavailable() {
        var result = comparator.compare(
                ingredient(), List.of());

        assertThat(result.comparableOffers()).isEmpty();
        assertThat(result.bestPurchaseOffer()).isNull();
        assertThat(result.bestConsumedCostOffer()).isNull();
    }

    @Test
    void returnsNoRecommendationWhenAllOffersAreIncompatible() {
        var invalid = offer(
                "Comercio A", "1", RecipeIngredientUnit.LITER, "600");

        var result = comparator.compare(
                ingredient(), List.of(invalid));

        assertThat(result.comparableOffers()).isEmpty();
        assertThat(result.rejectedOffers()).hasSize(1);
        assertThat(result.bestPurchaseOffer()).isNull();
        assertThat(result.bestConsumedCostOffer()).isNull();
    }

    @Test
    void usesLowerConsumedCostWhenPurchaseCostsAreEqual() {
        var large = offer(
                "Comercio A", "1", RecipeIngredientUnit.KILOGRAM, "1000");

        var exact = offer(
                "Comercio B", "500", RecipeIngredientUnit.GRAM, "600");

        var result = comparator.compare(
                ingredient(), List.of(exact, large));

        assertThat(result.bestPurchaseOffer().purchaseCostCrc())
                .isEqualByComparingTo("3000");

        assertThat(result.bestPurchaseOffer().offer()).isEqualTo(large);
        assertThat(result.bestConsumedCostOffer().offer()).isEqualTo(large);
    }
}
