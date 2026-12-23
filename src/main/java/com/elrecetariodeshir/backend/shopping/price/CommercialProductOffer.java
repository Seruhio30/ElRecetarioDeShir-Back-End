package com.elrecetariodeshir.backend.shopping.price;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;

import com.elrecetariodeshir.backend.recipe.RecipeIngredientUnit;

public record CommercialProductOffer(
        String retailer,
        String productName,
        BigDecimal packageQuantity,
        RecipeIngredientUnit packageUnit,
        BigDecimal priceCrc,
        URI sourceUrl,
        Instant observedAt) {

    public CommercialProductOffer {
        if (retailer == null || retailer.isBlank()
                || productName == null || productName.isBlank()) {
            throw new IllegalArgumentException(
                    "Retailer and product name are required.");
        }

        if (packageQuantity == null || packageQuantity.signum() <= 0
                || packageUnit == null) {
            throw new IllegalArgumentException(
                    "Valid package quantity and unit are required.");
        }

        if (priceCrc == null || priceCrc.signum() <= 0) {
            throw new IllegalArgumentException(
                    "Price must be positive.");
        }

        if (sourceUrl == null
                || !"https".equalsIgnoreCase(sourceUrl.getScheme())
                || sourceUrl.getHost() == null
                || sourceUrl.getUserInfo() != null
                || observedAt == null) {
            throw new IllegalArgumentException(
                    "Source URL and observation date are required.");
        }
    }
}
