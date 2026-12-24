package com.elrecetariodeshir.backend.shopping.search;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.elrecetariodeshir.backend.recipe.*;
import com.elrecetariodeshir.backend.shopping.price.CommercialProductOffer;
import com.elrecetariodeshir.backend.testsupport.DatabaseIntegrationTest;

@DatabaseIntegrationTest
@AutoConfigureMockMvc
@Transactional
class ShoppingPriceSearchControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RecipeRepository repository;

    @MockitoBean
    private ProductSearchCoordinator coordinator;

    private Recipe fixture() {
        var recipe = new Recipe(
                "commercial-search-fixture",
                "Commercial Search Fixture",
                null,
                RecipeCategory.NATIONAL,
                "CR",
                RecipeType.MAIN_COURSE,
                RecipeDifficulty.EASY,
                30,
                RecipeStatus.DRAFT);

        recipe.setYieldQuantity(new BigDecimal("4"));
        recipe.setYieldUnit(RecipeYieldUnit.SERVING);

        recipe.addIngredient(new RecipeIngredient(
                0, "Harina", new BigDecimal("500"),
                null, RecipeIngredientUnit.GRAM, null, "500 g harina"));

        recipe.addIngredient(new RecipeIngredient(
                1, "Harina", new BigDecimal("100"),
                null, RecipeIngredientUnit.GRAM, null, "100 g harina"));

        recipe.addStep(new RecipeStep(0, "Preparar la receta."));

        return repository.saveAndFlush(recipe);
    }

    private String request(String quantity) {
        return """
                {
                  "people": 20,
                  "baseServings": null,
                  "sourcePosition": 0,
                  "expectedName": "Harina",
                  "expectedQuantity": %s,
                  "expectedQuantityMax": null,
                  "expectedUnit": "GRAM",
                  "expectedNotes": null
                }
                """.formatted(quantity);
    }

    private ProductSearchExecution simulatedSearch() {
        Instant date = Instant.parse("2026-12-23T12:00:00Z");

        var offer = new CommercialProductOffer(
                "Comercio de prueba",
                "Harina 1 kg",
                BigDecimal.ONE,
                RecipeIngredientUnit.KILOGRAM,
                new BigDecimal("900"),
                URI.create("https://example.com/harina"),
                date);

        return new ProductSearchExecution(
                new ProductSearchResult(
                        List.of(offer), List.of(), "resp_simulated",
                        1, 1500, 300, date),
                false);
    }

    @Test
    void calculatesCommercialComparisonFromStoredRecipe() throws Exception {
        var recipe = fixture();

        when(coordinator.search(any(ProductSearchQuery.class)))
                .thenReturn(simulatedSearch());

        mockMvc.perform(post(
                        "/api/admin/recipes/{id}/shopping-price-search",
                        recipe.getId())
                        .with(user("sergio").authorities(() -> "ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("3000")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ingredient.requiredQuantity").value(3000))
                .andExpect(jsonPath("$.search.fromCache").value(false))
                .andExpect(jsonPath(
                        "$.comparison.bestPurchaseOffer.packagesToBuy").value(3))
                .andExpect(jsonPath(
                        "$.comparison.bestPurchaseOffer.purchaseCostCrc").value(2700));

        var captor = ArgumentCaptor.forClass(ProductSearchQuery.class);

        verify(coordinator).search(captor.capture());

        assertThat(captor.getValue().requiredQuantity())
                .isEqualByComparingTo("3000");
    }

    @Test
    void rejectsStaleShoppingQuantityBeforeSearching() throws Exception {
        var recipe = fixture();

        mockMvc.perform(post(
                        "/api/admin/recipes/{id}/shopping-price-search",
                        recipe.getId())
                        .with(user("sergio").authorities(() -> "ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("1000")))
                .andExpect(status().isConflict());

        verifyNoInteractions(coordinator);
    }

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(post(
                        "/api/admin/recipes/1/shopping-price-search")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("3000")))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(coordinator);
    }

    @Test
    void requiresAdminAuthorityAndCsrf() throws Exception {
        mockMvc.perform(post(
                        "/api/admin/recipes/1/shopping-price-search")
                        .with(user("visitor").authorities(() -> "USER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("3000")))
                .andExpect(status().isForbidden());

        mockMvc.perform(post(
                        "/api/admin/recipes/1/shopping-price-search")
                        .with(user("sergio").authorities(() -> "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("3000")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(coordinator);
    }

    @Test
    void returnsTooManyRequestsWhenQuotaIsExhausted() throws Exception {
        var recipe = fixture();

        when(coordinator.search(any()))
                .thenThrow(new ProductSearchException(
                        ProductSearchException.Code.QUOTA_EXHAUSTED,
                        "Quota reached"));

        mockMvc.perform(post(
                        "/api/admin/recipes/{id}/shopping-price-search",
                        recipe.getId())
                        .with(user("sergio").authorities(() -> "ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("3000")))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("QUOTA_EXHAUSTED"));
    }

    @Test
    void reportsDisabledSearchWithoutExposingConfiguration() throws Exception {
        var recipe = fixture();

        when(coordinator.search(any()))
                .thenThrow(new ProductSearchException(
                        ProductSearchException.Code.DISABLED,
                        "Search disabled"));

        mockMvc.perform(post(
                        "/api/admin/recipes/{id}/shopping-price-search",
                        recipe.getId())
                        .with(user("sergio").authorities(() -> "ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("3000")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("DISABLED"));
    }

    @Test
    void rejectsUnknownRecipe() throws Exception {
        mockMvc.perform(post(
                        "/api/admin/recipes/999999999/shopping-price-search")
                        .with(user("sergio").authorities(() -> "ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("3000")))
                .andExpect(status().isNotFound());

        verifyNoInteractions(coordinator);
    }

    @Test
    void rejectsInvalidRequestBeforeSearching() throws Exception {
        var recipe = fixture();

        mockMvc.perform(post(
                        "/api/admin/recipes/{id}/shopping-price-search",
                        recipe.getId())
                        .with(user("sergio").authorities(() -> "ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request("3000")
                                .replace("\"people\": 20", "\"people\": 0")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(coordinator);
    }
}
