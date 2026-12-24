package com.elrecetariodeshir.backend.shopping.search;

import java.math.BigDecimal;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.elrecetariodeshir.backend.admin.recipe.AdminRecipeConflictException;
import com.elrecetariodeshir.backend.admin.recipe.AdminRecipeValidationException;
import com.elrecetariodeshir.backend.shopping.RecipeShoppingPlan;
import com.elrecetariodeshir.backend.shopping.RecipeShoppingPlan.ConsolidatedIngredient;
import com.elrecetariodeshir.backend.shopping.RecipeShoppingService;
import com.elrecetariodeshir.backend.shopping.price.ShoppingOfferComparator;

@Service
public class ShoppingPriceSearchService {

    private final RecipeShoppingService shoppingService;
    private final ProductSearchCoordinator coordinator;

    private final ShoppingOfferComparator comparator =
            new ShoppingOfferComparator();

    public ShoppingPriceSearchService(
            RecipeShoppingService shoppingService,
            ProductSearchCoordinator coordinator) {

        this.shoppingService = shoppingService;
        this.coordinator = coordinator;
    }

    public ShoppingPriceSearchResponse search(
            Long recipeId,
            ShoppingPriceSearchRequest request) {

        var plan = shoppingService.calculate(
                recipeId,
                request.people(),
                request.baseServings());

        if (plan.status()
                == RecipeShoppingPlan.Status.BASE_SERVINGS_REQUIRED) {
            throw new AdminRecipeValidationException(
                    "Recipe base servings must be confirmed.");
        }

        ConsolidatedIngredient ingredient =
                plan.consolidatedIngredients().stream()
                        .filter(item -> item.sourcePositions()
                                .contains(request.sourcePosition()))
                        .findFirst()
                        .orElseThrow(() -> new AdminRecipeConflictException(
                                "Shopping ingredient no longer exists."));

        if (!ingredient.warnings().isEmpty()
                || ingredient.requiredQuantity() == null
                || ingredient.requiredUnit() == null) {
            throw new AdminRecipeValidationException(
                    "Ingredient requires review before searching.");
        }

        if (!matches(ingredient, request)) {
            throw new AdminRecipeConflictException(
                    "Shopping ingredient changed. Recalculate the shopping list.");
        }

        BigDecimal target = ingredient.requiredQuantityMax() != null
                ? ingredient.requiredQuantityMax()
                : ingredient.requiredQuantity();

        var query = new ProductSearchQuery(
                ingredient.name(),
                ingredient.notes(),
                target,
                ingredient.requiredUnit());

        ProductSearchExecution execution = coordinator.search(query);

        return new ShoppingPriceSearchResponse(
                ingredient,
                execution,
                comparator.compare(
                        ingredient,
                        execution.result().offers()));
    }

    private boolean matches(
            ConsolidatedIngredient ingredient,
            ShoppingPriceSearchRequest request) {

        return Objects.equals(ingredient.name(), request.expectedName())
                && Objects.equals(
                        ingredient.notes(), request.expectedNotes())
                && ingredient.requiredUnit() == request.expectedUnit()
                && equalQuantity(
                        ingredient.requiredQuantity(),
                        request.expectedQuantity())
                && equalQuantity(
                        ingredient.requiredQuantityMax(),
                        request.expectedQuantityMax());
    }

    private boolean equalQuantity(BigDecimal first, BigDecimal second) {
        return first == null
                ? second == null
                : second != null && first.compareTo(second) == 0;
    }
}
