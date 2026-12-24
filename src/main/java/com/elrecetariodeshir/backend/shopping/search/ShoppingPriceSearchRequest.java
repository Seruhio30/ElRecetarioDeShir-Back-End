package com.elrecetariodeshir.backend.shopping.search;

import java.math.BigDecimal;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.elrecetariodeshir.backend.recipe.RecipeIngredientUnit;

public record ShoppingPriceSearchRequest(
        @NotNull @Min(1) @Max(10000) Integer people,
        BigDecimal baseServings,
        @NotNull @Min(0) Integer sourcePosition,
        @NotBlank @Size(max = 300) String expectedName,
        @NotNull BigDecimal expectedQuantity,
        BigDecimal expectedQuantityMax,
        @NotNull RecipeIngredientUnit expectedUnit,
        @Size(max = 500) String expectedNotes) {
}
