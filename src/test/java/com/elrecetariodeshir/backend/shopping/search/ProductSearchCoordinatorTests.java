package com.elrecetariodeshir.backend.shopping.search;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import com.elrecetariodeshir.backend.recipe.RecipeIngredientUnit;
import com.elrecetariodeshir.backend.shopping.price.CommercialProductOffer;

class ProductSearchCoordinatorTests {

    private static final Instant NOW =
            Instant.parse("2026-12-23T02:00:00Z");

    private final ProductSearchCache cache = mock(ProductSearchCache.class);
    private final ProductSearchQuotaService quota =
            mock(ProductSearchQuotaService.class);
    private final ProductSearchProvider provider =
            mock(ProductSearchProvider.class);

    @SuppressWarnings("unchecked")
    private final ObjectProvider<ProductSearchProvider> providers =
            mock(ObjectProvider.class);

    private final ProductSearchQuery query = new ProductSearchQuery(
            "Harina", null, new BigDecimal("2500"),
            RecipeIngredientUnit.GRAM);

    @BeforeEach
    void configureMocks() {
        when(cache.key(query, "gpt-6-luna")).thenReturn("cache-key");
        when(cache.find("cache-key", NOW)).thenReturn(Optional.empty());
        when(providers.getIfAvailable()).thenReturn(provider);
    }

    private ProductSearchCoordinator coordinator(boolean enabled) {
        return new ProductSearchCoordinator(
                cache,
                quota,
                providers,
                new OpenAiProductSearchProperties(
                        enabled,
                        enabled ? "fake-key" : "",
                        "gpt-6-luna", 3, 2500, 45),
                new ProductSearchLimitsProperties(2, 10, 24),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private ProductSearchResult result() {
        var offer = new CommercialProductOffer(
                "Comercio de prueba",
                "Harina 1 kg",
                BigDecimal.ONE,
                RecipeIngredientUnit.KILOGRAM,
                new BigDecimal("900"),
                URI.create("https://example.com/product"),
                NOW);

        return new ProductSearchResult(
                List.of(offer), List.of(),
                "resp_test", 1, 1500, 300, NOW);
    }

    @Test
    void usesCacheWithoutReservingQuotaOrCallingProvider() {
        when(cache.find("cache-key", NOW))
                .thenReturn(Optional.of(result()));

        var execution = coordinator(true).search(query);

        assertThat(execution.fromCache()).isTrue();
        verifyNoInteractions(quota, provider);
    }

    @Test
    void reservesQuotaBeforeSearchingAndStoresResult() {
        var result = result();
        when(provider.search(query)).thenReturn(result);

        var execution = coordinator(true).search(query);

        assertThat(execution.fromCache()).isFalse();

        var order = inOrder(quota, provider, cache);

        order.verify(quota).reserve(LocalDate.of(2026, 12, 22));
        order.verify(provider).search(query);
        order.verify(cache).save(
                "cache-key", result, NOW.plusSeconds(86400));
    }

    @Test
    void blocksNewSearchWhenProviderIsDisabled() {
        assertThatThrownBy(() -> coordinator(false).search(query))
                .isInstanceOf(ProductSearchException.class);

        verifyNoInteractions(quota, provider);
    }

    @Test
    void doesNotCallProviderWhenQuotaIsExhausted() {
        doThrow(new ProductSearchException("Limit reached"))
                .when(quota).reserve(LocalDate.of(2026, 12, 22));

        assertThatThrownBy(() -> coordinator(true).search(query))
                .isInstanceOf(ProductSearchException.class);

        verifyNoInteractions(provider);
    }

    @Test
    void doesNotStoreFailedProviderResponse() {
        when(provider.search(query))
                .thenThrow(new ProductSearchException("Provider error"));

        assertThatThrownBy(() -> coordinator(true).search(query))
                .isInstanceOf(ProductSearchException.class);

        verify(quota).reserve(LocalDate.of(2026, 12, 22));
        verify(cache, never()).save(anyString(), any(), any());
    }

    @Test
    void cachesEmptyResultsForOnlyOneHour() {
        var empty = new ProductSearchResult(
                List.of(), List.of("No offers"),
                "resp_test", 1, 1000, 100, NOW);

        when(provider.search(query)).thenReturn(empty);

        coordinator(true).search(query);

        verify(cache).save(
                "cache-key", empty, NOW.plusSeconds(3600));
    }

    @Test
    void rejectsUnsupportedUnitsBeforeCommercialSearch() {
        var unsupported = new ProductSearchQuery(
                "Harina", null, new BigDecimal("2"),
                RecipeIngredientUnit.CUP);

        assertThatThrownBy(() -> coordinator(true).search(unsupported))
                .isInstanceOf(ProductSearchException.class);

        verifyNoInteractions(cache, quota, provider);
    }
}
