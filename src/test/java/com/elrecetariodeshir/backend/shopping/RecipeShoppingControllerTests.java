package com.elrecetariodeshir.backend.shopping;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.elrecetariodeshir.backend.recipe.*;
import com.elrecetariodeshir.backend.testsupport.DatabaseIntegrationTest;

@DatabaseIntegrationTest
@AutoConfigureMockMvc
@Transactional
class RecipeShoppingControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RecipeRepository repository;

    @Test
    void calculatesShoppingListForTwentyPeople() throws Exception {
        Recipe recipe = fixture(true);

        mockMvc.perform(get("/api/admin/recipes/{id}/shopping-list", recipe.getId())
                        .with(user("sergio").authorities(() -> "ADMIN"))
                        .param("people", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY"))
                .andExpect(jsonPath("$.people").value(20))
                .andExpect(jsonPath("$.baseServings").value(4))
                .andExpect(jsonPath("$.scaleFactor").value(5))
                .andExpect(jsonPath("$.ingredients[0].requiredQuantity").value(2500))
                .andExpect(jsonPath("$.ingredients[0].requiredUnit").value("GRAM"));

        mockMvc.perform(get("/api/admin/recipes/{id}", recipe.getId())
                        .with(user("sergio").authorities(() -> "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ingredients[0].quantity").value(500))
                .andExpect(jsonPath("$.yieldQuantity").value(4));
    }

    @Test
    void requiresExplicitBaseForAmbiguousYield() throws Exception {
        Recipe recipe = fixture(false);

        mockMvc.perform(get("/api/admin/recipes/{id}/shopping-list", recipe.getId())
                        .with(user("sergio").authorities(() -> "ADMIN"))
                        .param("people", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BASE_SERVINGS_REQUIRED"));

        mockMvc.perform(get("/api/admin/recipes/{id}/shopping-list", recipe.getId())
                        .with(user("sergio").authorities(() -> "ADMIN"))
                        .param("people", "20")
                        .param("baseServings", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY"))
                .andExpect(jsonPath("$.ingredients[0].requiredQuantity").value(2500));
    }

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/admin/recipes/1/shopping-list")
                        .param("people", "20"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void requiresAdminAuthority() throws Exception {
        mockMvc.perform(get("/api/admin/recipes/1/shopping-list")
                        .with(user("visitor").authorities(() -> "USER"))
                        .param("people", "20"))
                .andExpect(status().isForbidden());
    }

    @Test
    void returnsNotFoundForUnknownRecipe() throws Exception {
        mockMvc.perform(get("/api/admin/recipes/999999999/shopping-list")
                        .with(user("sergio").authorities(() -> "ADMIN"))
                        .param("people", "20"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void rejectsInvalidParameters() throws Exception {
        Recipe recipe = fixture(true);

        for (String value : new String[]{"0", "-1", "10001", "abc"}) {
            mockMvc.perform(get("/api/admin/recipes/{id}/shopping-list", recipe.getId())
                            .with(user("sergio").authorities(() -> "ADMIN"))
                            .param("people", value))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        }

        mockMvc.perform(get("/api/admin/recipes/{id}/shopping-list", recipe.getId())
                        .with(user("sergio").authorities(() -> "ADMIN")))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/admin/recipes/{id}/shopping-list", recipe.getId())
                        .with(user("sergio").authorities(() -> "ADMIN"))
                        .param("people", "20")
                        .param("baseServings", "0"))
                .andExpect(status().isBadRequest());
    }

    private Recipe fixture(boolean fixedServings) {
        Recipe recipe = new Recipe(
                "shopping-test-fixture",
                "Shopping Test Fixture",
                null,
                RecipeCategory.NATIONAL,
                "CR",
                RecipeType.MAIN_COURSE,
                RecipeDifficulty.EASY,
                30,
                RecipeStatus.DRAFT);

        recipe.setYieldQuantity(new BigDecimal("4"));
        recipe.setYieldUnit(fixedServings
                ? RecipeYieldUnit.SERVING
                : RecipeYieldUnit.UNIT);

        recipe.addIngredient(new RecipeIngredient(
                0,
                "Harina",
                new BigDecimal("500"),
                null,
                RecipeIngredientUnit.GRAM,
                null,
                "500 g Harina"));

        recipe.addStep(new RecipeStep(0, "Preparar la receta."));

        return repository.saveAndFlush(recipe);
    }

    @Test
    void returnsDetailedAndConsolidatedIngredients() throws Exception {
        Recipe recipe = fixture(true);

        recipe.addIngredient(new RecipeIngredient(
                1,
                "Harina",
                new BigDecimal("100"),
                null,
                RecipeIngredientUnit.GRAM,
                null,
                "100 g Harina"));

        repository.saveAndFlush(recipe);

        mockMvc.perform(get("/api/admin/recipes/{id}/shopping-list", recipe.getId())
                        .with(user("sergio").authorities(() -> "ADMIN"))
                        .param("people", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ingredients.length()").value(2))
                .andExpect(jsonPath("$.consolidatedIngredients.length()").value(1))
                .andExpect(jsonPath("$.consolidatedIngredients[0].name")
                        .value("Harina"))
                .andExpect(jsonPath("$.consolidatedIngredients[0].requiredQuantity")
                        .value(3000))
                .andExpect(jsonPath("$.consolidatedIngredients[0].requiredUnit")
                        .value("GRAM"))
                .andExpect(jsonPath("$.consolidatedIngredients[0].sourcePositions.length()")
                        .value(2));
    }
}
