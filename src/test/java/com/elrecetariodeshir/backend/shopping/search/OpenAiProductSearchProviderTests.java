package com.elrecetariodeshir.backend.shopping.search;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import com.elrecetariodeshir.backend.recipe.RecipeIngredientUnit;

class OpenAiProductSearchProviderTests {

    private static final Instant NOW =
            Instant.parse("2026-12-23T12:00:00Z");

    private static final String SOURCE =
            "https://example.com/harina";

    private final ObjectMapper mapper = new ObjectMapper();

    private final OpenAiProductSearchResponseParser parser =
            new OpenAiProductSearchResponseParser();

    private OpenAiProductSearchProperties properties(boolean enabled) {
        return new OpenAiProductSearchProperties(
                enabled,
                enabled ? "test-key-not-real" : "",
                "gpt-6-luna",
                3,
                2500,
                45);
    }

    private ProductSearchQuery query() {
        return new ProductSearchQuery(
                "Harina",
                "Harina fuerte",
                new BigDecimal("2500"),
                RecipeIngredientUnit.GRAM);
    }

    private ObjectNode offer() {
        ObjectNode offer = mapper.createObjectNode();

        offer.put("retailer", "Comercio de prueba");
        offer.put("productName", "Harina fuerte 1 kg");
        offer.put("packageQuantity", 1);
        offer.put("packageUnit", "KILOGRAM");
        offer.put("priceCrc", 900);
        offer.put("currency", "CRC");
        offer.put("countryCode", "CR");
        offer.put("sourceUrl", SOURCE);

        return offer;
    }

    private ObjectNode simulatedResponse(ObjectNode... offers) {
        ObjectNode data = mapper.createObjectNode();
        var array = data.putArray("offers");

        for (ObjectNode offer : offers) {
            array.add(offer);
        }

        data.putArray("warnings");

        ObjectNode root = mapper.createObjectNode();

        root.put("id", "resp_simulated");
        root.put("status", "completed");

        root.putObject("usage")
                .put("input_tokens", 1500)
                .put("output_tokens", 300);

        var output = root.putArray("output");

        ObjectNode search = output.addObject()
                .put("type", "web_search_call")
                .put("status", "completed");

        search.putObject("action")
                .putArray("sources")
                .addObject()
                .put("type", "url")
                .put("url", SOURCE);

        output.addObject()
                .put("type", "message")
                .put("role", "assistant")
                .put("status", "completed")
                .putArray("content")
                .addObject()
                .put("type", "output_text")
                .put("text", data.toString());

        return root;
    }

    @Test
    void buildsControlledWebSearchRequest() {
        var request = new OpenAiProductSearchRequestFactory()
                .build(query(), properties(true));

        assertThat(request.path("model").asText()).isEqualTo("gpt-6-luna");
        assertThat(request.path("store").asBoolean()).isFalse();
        assertThat(request.path("max_tool_calls").asInt()).isEqualTo(3);
        assertThat(request.path("max_output_tokens").asInt()).isEqualTo(2500);
        assertThat(request.path("tools").get(0).path("type").asText())
                .isEqualTo("web_search");

        assertThat(request.path("text").path("format").path("strict").asBoolean())
                .isTrue();

        assertThat(request.toString()).doesNotContain("test-key-not-real");
    }

    @Test
    void parsesOfferAndUsageSuccessfully() {
        var result = parser.parse(
                simulatedResponse(offer()).toString(), NOW);

        assertThat(result.offers()).hasSize(1);
        assertThat(result.offers().getFirst().priceCrc())
                .isEqualByComparingTo("900");

        assertThat(result.offers().getFirst().packageUnit())
                .isEqualTo(RecipeIngredientUnit.KILOGRAM);

        assertThat(result.webSearchCalls()).isEqualTo(1);
        assertThat(result.inputTokens()).isEqualTo(1500);
        assertThat(result.outputTokens()).isEqualTo(300);
        assertThat(result.searchedAt()).isEqualTo(NOW);
    }

    @Test
    void rejectsOfferWithInventedSource() {
        var invalid = offer().put(
                "sourceUrl", "https://example.com/invented");

        var result = parser.parse(simulatedResponse(invalid).toString(), NOW);

        assertThat(result.offers()).isEmpty();
        assertThat(result.warnings()).isNotEmpty();
    }

    @Test
    void rejectsIncorrectCurrencyAndCountry() {
        var wrongCurrency = offer().put("currency", "USD");
        var wrongCountry = offer().put("countryCode", "US");

        var result = parser.parse(
                simulatedResponse(wrongCurrency, wrongCountry)
                        .toString(), NOW);

        assertThat(result.offers()).isEmpty();
    }

    @Test
    void rejectsInvalidPriceAndPackageQuantity() {
        var invalidPrice = offer().put("priceCrc", -100);
        var invalidQuantity = offer().put("packageQuantity", 0);

        var result = parser.parse(
                simulatedResponse(invalidPrice, invalidQuantity)
                        .toString(), NOW);

        assertThat(result.offers()).isEmpty();
    }

    @Test
    void keepsValidOffersWhenOtherOffersAreInvalid() {
        var invalid = offer().put("priceCrc", 0);

        var result = parser.parse(
                simulatedResponse(invalid, offer()).toString(), NOW);

        assertThat(result.offers()).hasSize(1);
        assertThat(result.warnings()).isNotEmpty();
    }

    @Test
    void rejectsIncompleteResponse() {
        var response = simulatedResponse(offer())
                .put("status", "incomplete");

        assertThatThrownBy(() -> parser.parse(response.toString(), NOW))
                .isInstanceOf(ProductSearchException.class);
    }

    @Test
    void rejectsResponseWithoutCompletedWebSearch() {
        var response = simulatedResponse(offer());

        ((ObjectNode) response.path("output").get(0))
                .put("status", "failed");

        assertThatThrownBy(() -> parser.parse(response.toString(), NOW))
                .isInstanceOf(ProductSearchException.class);
    }

    @Test
    void rejectsResponseWithoutUsageInformation() {
        var response = simulatedResponse(offer());
        response.remove("usage");

        assertThatThrownBy(() -> parser.parse(response.toString(), NOW))
                .isInstanceOf(ProductSearchException.class);
    }

    @Test
    void disabledProviderNeverInvokesTransport() {
        AtomicInteger calls = new AtomicInteger();

        var provider = new OpenAiProductSearchProvider(
                properties(false),
                request -> {
                    calls.incrementAndGet();
                    return simulatedResponse(offer()).toString();
                },
                Clock.fixed(NOW, ZoneOffset.UTC));

        assertThatThrownBy(() -> provider.search(query()))
                .isInstanceOf(ProductSearchException.class);

        assertThat(calls.get()).isZero();
    }

    @Test
    void providerCanCompleteSearchUsingSimulatedTransport() {
        AtomicInteger calls = new AtomicInteger();

        var provider = new OpenAiProductSearchProvider(
                properties(true),
                request -> {
                    calls.incrementAndGet();
                    return simulatedResponse(offer()).toString();
                },
                Clock.fixed(NOW, ZoneOffset.UTC));

        var result = provider.search(query());

        assertThat(calls.get()).isEqualTo(1);
        assertThat(result.offers()).hasSize(1);
    }

    @Test
    void configurationRequiresKeyWhenEnabledAndRedactsSecrets() {
        assertThatThrownBy(() -> new OpenAiProductSearchProperties(
                true, "", "gpt-6-luna", 3, 2500, 45))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(properties(true).toString())
                .doesNotContain("test-key-not-real")
                .contains("REDACTED");
    }
}
