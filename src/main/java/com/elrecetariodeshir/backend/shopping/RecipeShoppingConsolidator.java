package com.elrecetariodeshir.backend.shopping;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.elrecetariodeshir.backend.recipe.RecipeIngredientUnit;
import com.elrecetariodeshir.backend.shopping.RecipeShoppingPlan.Ingredient;
import com.elrecetariodeshir.backend.shopping.RecipeShoppingPlan.ConsolidatedIngredient;

public final class RecipeShoppingConsolidator {

    private RecipeShoppingConsolidator() {
    }

    public static List<ConsolidatedIngredient> consolidate(
            List<Ingredient> ingredients) {

        Map<Key, ConsolidatedIngredient> groups =
                new LinkedHashMap<>();

        int sequence = 0;

        for (Ingredient ingredient : ingredients) {
            boolean separate = requiresSeparateGroup(ingredient);

            Key key = new Key(
                    normalize(ingredient.name()),
                    ingredient.requiredUnit(),
                    normalize(ingredient.notes()),
                    separate ? ++sequence : null);

            var item = new ConsolidatedIngredient(
                    ingredient.name() != null && !ingredient.name().isBlank()
                            ? ingredient.name()
                            : ingredient.displayText(),
                    ingredient.requiredQuantity(),
                    ingredient.requiredQuantityMax(),
                    ingredient.requiredUnit(),
                    ingredient.notes(),
                    List.of(ingredient.position()),
                    ingredient.warnings());

            groups.merge(key, item, RecipeShoppingConsolidator::combine);
        }

        return List.copyOf(groups.values());
    }

    private static boolean requiresSeparateGroup(Ingredient ingredient) {
        return !ingredient.warnings().isEmpty()
                || ingredient.requiredQuantity() == null
                || ingredient.requiredUnit() == null
                || ingredient.name() == null
                || ingredient.name().isBlank()
                || ingredient.requiredUnit() == RecipeIngredientUnit.PACKAGE
                || ingredient.requiredUnit() == RecipeIngredientUnit.PORTION;
    }

    private static ConsolidatedIngredient combine(
            ConsolidatedIngredient first,
            ConsolidatedIngredient second) {

        BigDecimal quantity = first.requiredQuantity()
                .add(second.requiredQuantity());

        BigDecimal maximum = upperBound(first)
                .add(upperBound(second));

        List<Integer> positions =
                new ArrayList<>(first.sourcePositions());

        positions.addAll(second.sourcePositions());

        return new ConsolidatedIngredient(
                first.name(),
                quantity,
                maximum.compareTo(quantity) == 0 ? null : maximum,
                first.requiredUnit(),
                first.notes(),
                positions,
                List.of());
    }

    private static BigDecimal upperBound(ConsolidatedIngredient item) {
        return item.requiredQuantityMax() != null
                ? item.requiredQuantityMax()
                : item.requiredQuantity();
    }

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }

        return Normalizer.normalize(value, Normalizer.Form.NFC)
                .replaceAll("(?U)\\s+", " ")
                .trim()
                .toLowerCase(Locale.ROOT);
    }

    private record Key(
            String name,
            RecipeIngredientUnit unit,
            String notes,
            Integer separateSequence) {
    }
}
