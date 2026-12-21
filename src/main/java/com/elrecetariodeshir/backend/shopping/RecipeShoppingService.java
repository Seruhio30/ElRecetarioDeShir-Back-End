package com.elrecetariodeshir.backend.shopping;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.elrecetariodeshir.backend.admin.recipe.AdminRecipeNotFoundException;
import com.elrecetariodeshir.backend.admin.recipe.AdminRecipeValidationException;
import com.elrecetariodeshir.backend.recipe.Recipe;
import com.elrecetariodeshir.backend.recipe.RecipeRepository;

@Service
public class RecipeShoppingService {

    private final RecipeRepository recipeRepository;
    private final RecipeShoppingCalculator calculator =
            new RecipeShoppingCalculator();

    public RecipeShoppingService(RecipeRepository recipeRepository) {
        this.recipeRepository = recipeRepository;
    }

    @Transactional(readOnly = true)
    public RecipeShoppingPlan calculate(
            Long recipeId,
            int people,
            BigDecimal baseServings) {

        if (recipeId == null || recipeId <= 0) {
            throw new AdminRecipeNotFoundException();
        }

        if (baseServings != null
                && (baseServings.scale() > 3
                    || baseServings.scale() < -4
                    || baseServings.compareTo(new BigDecimal("0.001")) < 0
                    || baseServings.compareTo(new BigDecimal("10000")) > 0)) {
            throw new AdminRecipeValidationException(
                    "Invalid base servings.");
        }

        Recipe recipe = recipeRepository.findById(recipeId)
                .orElseThrow(AdminRecipeNotFoundException::new);

        try {
            return calculator.calculate(recipe, people, baseServings);
        } catch (IllegalArgumentException exception) {
            throw new AdminRecipeValidationException(
                    exception.getMessage());
        }
    }
}
