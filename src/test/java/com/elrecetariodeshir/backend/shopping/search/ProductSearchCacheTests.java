package com.elrecetariodeshir.backend.shopping.search;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import com.elrecetariodeshir.backend.recipe.RecipeIngredientUnit;
import com.elrecetariodeshir.backend.shopping.price.CommercialProductOffer;
import com.elrecetariodeshir.backend.testsupport.DatabaseIntegrationTest;

@DatabaseIntegrationTest
@Transactional
class ProductSearchCacheTests {

    private static final Instant NOW =
            Instant.parse("2026-12-23T12:00:00Z");

    @Autowired
    private ProductSearchCache cache;

    private ProductSearchQuery query(String quantity, String notes) {
        return new ProductSearchQuery(
                "Harina cache test",
                notes,
                new BigDecimal(quantity),
                RecipeIngredientUnit.GRAM);
    }

    private ProductSearchResult result(String price) {
        var offer = new CommercialProductOffer(
                "Comercio de prueba",
                "Harina 1 kg",
                BigDecimal.ONE,
                RecipeIngredientUnit.KILOGRAM,
                new BigDecimal(price),
                URI.create("https://example.com/product"),
                NOW);

        return new ProductSearchResult(
                List.of(offer),
                List.of(),
                "resp_test",
                1,
                1500,
                300,
                NOW);
    }

    @Test
    void persistsAndRestoresCommercialResult() {
        String key = cache.key(query("2500", null), "test-model");

        cache.save(key, result("900"), NOW.plusSeconds(3600));

        var restored = cache.find(key, NOW).orElseThrow();

        assertThat(restored.offers()).hasSize(1);
        assertThat(restored.offers().getFirst().priceCrc())
                .isEqualByComparingTo("900");

        assertThat(restored.offers().getFirst().sourceUrl())
                .isEqualTo(URI.create("https://example.com/product"));

        assertThat(restored.searchedAt()).isEqualTo(NOW);
        assertThat(restored.inputTokens()).isEqualTo(1500);
    }

    @Test
    void doesNotReturnExpiredResults() {
        String key = cache.key(query("2500", null), "test-model");

        cache.save(key, result("900"), NOW.plusSeconds(3600));

        assertThat(cache.find(key, NOW.plusSeconds(3599))).isPresent();
        assertThat(cache.find(key, NOW.plusSeconds(3600))).isEmpty();
    }

    @Test
    void replacesOlderCachedResult() {
        String key = cache.key(query("2500", null), "test-model");

        cache.save(key, result("900"), NOW.plusSeconds(3600));
        cache.save(key, result("850"), NOW.plusSeconds(7200));

        assertThat(cache.find(key, NOW).orElseThrow()
                .offers().getFirst().priceCrc())
                .isEqualByComparingTo("850");
    }

    @Test
    void separatesQueriesByQuantitySpecificationsAndModel() {
        String key = cache.key(query("2500", null), "test-model");

        assertThat(cache.key(query("2500.000", null), "test-model"))
                .isEqualTo(key);

        assertThat(cache.key(query("5000", null), "test-model"))
                .isNotEqualTo(key);

        assertThat(cache.key(query("2500", "Integral"), "test-model"))
                .isNotEqualTo(key);

        assertThat(cache.key(query("2500", null), "another-model"))
                .isNotEqualTo(key);
    }
}
