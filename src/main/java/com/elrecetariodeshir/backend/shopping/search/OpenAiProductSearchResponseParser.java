package com.elrecetariodeshir.backend.shopping.search;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.elrecetariodeshir.backend.recipe.RecipeIngredientUnit;
import com.elrecetariodeshir.backend.shopping.price.CommercialProductOffer;

public final class OpenAiProductSearchResponseParser {

    private final ObjectMapper mapper = new ObjectMapper()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    public ProductSearchResult parse(
            String response,
            Instant searchedAt) {

        JsonNode root = readJson(response);

        if (!"completed".equals(root.path("status").asText())
                || !root.path("output").isArray()) {
            throw new ProductSearchException(
                    "OpenAI response was incomplete or unsuccessful.");
        }

        Set<String> sources = new HashSet<>();
        String outputText = null;
        int searchCalls = 0;
        int completedSearches = 0;

        for (JsonNode item : root.path("output")) {
            String type = item.path("type").asText();

            if ("web_search_call".equals(type)) {
                searchCalls++;

                if ("completed".equals(item.path("status").asText())) {
                    completedSearches++;

                    for (JsonNode source :
                            item.path("action").path("sources")) {

                        if (source.path("url").isTextual()) {
                            sources.add(source.path("url").asText());
                        }
                    }
                }
            }

            if ("message".equals(type)
                    && "assistant".equals(item.path("role").asText())
                    && "completed".equals(item.path("status").asText())) {

                for (JsonNode content : item.path("content")) {
                    String contentType = content.path("type").asText();

                    if ("refusal".equals(contentType)) {
                        throw new ProductSearchException(
                                "OpenAI refused the product search.");
                    }

                    if ("output_text".equals(contentType)
                            && content.path("text").isTextual()) {

                        if (outputText != null) {
                            throw new ProductSearchException(
                                    "Unexpected multiple structured outputs.");
                        }

                        outputText = content.path("text").asText();

                        for (JsonNode annotation :
                                content.path("annotations")) {

                            if ("url_citation".equals(
                                    annotation.path("type").asText())
                                    && annotation.path("url").isTextual()) {
                                sources.add(annotation.path("url").asText());
                            }
                        }
                    }
                }
            }
        }

        if (completedSearches == 0 || outputText == null) {
            throw new ProductSearchException(
                    "A completed web search and structured output are required.");
        }

        JsonNode data = readJson(outputText);

        if (!data.path("offers").isArray()
                || !data.path("warnings").isArray()) {
            throw new ProductSearchException(
                    "Invalid commercial search response structure.");
        }

        List<String> warnings = new ArrayList<>();

        for (JsonNode warning : data.path("warnings")) {
            if (warning.isTextual() && warnings.size() < 10) {
                String text = warning.asText();

                warnings.add(text.substring(
                        0, Math.min(text.length(), 500)));
            }
        }

        Set<CommercialProductOffer> offers =
                new LinkedHashSet<>();

        int rejected = 0;

        for (JsonNode candidate : data.path("offers")) {
            if (offers.size() >= 5) {
                break;
            }

            try {
                offers.add(parseOffer(candidate, sources, searchedAt));
            } catch (IllegalArgumentException exception) {
                rejected++;
            }
        }

        if (rejected > 0) {
            warnings.add(
                    "Se descartaron " + rejected + " ofertas sin datos válidos.");
        }

        if (offers.isEmpty()) {
            warnings.add(
                    "No se encontraron ofertas con datos comerciales y fuentes válidas.");
        }

        JsonNode usage = root.path("usage");

        return new ProductSearchResult(
                List.copyOf(offers),
                warnings,
                root.path("id").asText(),
                searchCalls,
                readTokenCount(usage.path("input_tokens")),
                readTokenCount(usage.path("output_tokens")),
                searchedAt);
    }

    private CommercialProductOffer parseOffer(
            JsonNode candidate,
            Set<String> sources,
            Instant searchedAt) {

        String currency = requiredText(candidate, "currency", 3);
        String country = requiredText(candidate, "countryCode", 2);

        if (!"CRC".equals(currency) || !"CR".equals(country)) {
            throw new IllegalArgumentException(
                    "Offer must belong to the Costa Rican market.");
        }

        String url = requiredText(candidate, "sourceUrl", 2048);

        if (!sources.contains(url)) {
            throw new IllegalArgumentException(
                    "Product URL is not among returned sources.");
        }

        RecipeIngredientUnit unit = RecipeIngredientUnit.valueOf(
                requiredText(candidate, "packageUnit", 30));

        if (unit != RecipeIngredientUnit.GRAM
                && unit != RecipeIngredientUnit.KILOGRAM
                && unit != RecipeIngredientUnit.MILLILITER
                && unit != RecipeIngredientUnit.LITER
                && unit != RecipeIngredientUnit.UNIT) {

            throw new IllegalArgumentException(
                    "Invalid commercial package unit.");
        }

        return new CommercialProductOffer(
                requiredText(candidate, "retailer", 200),
                requiredText(candidate, "productName", 300),
                requiredNumber(candidate, "packageQuantity", 6),
                unit,
                requiredNumber(candidate, "priceCrc", 2),
                URI.create(url),
                searchedAt);
    }

    private String requiredText(
            JsonNode node, String field, int maxLength) {

        JsonNode value = node.path(field);

        if (!value.isTextual()
                || value.asText().isBlank()
                || value.asText().length() > maxLength) {
            throw new IllegalArgumentException(
                    "Invalid field: " + field);
        }

        return value.asText().trim();
    }

    private BigDecimal requiredNumber(
            JsonNode node, String field, int maxScale) {

        JsonNode value = node.path(field);

        if (!value.isNumber()) {
            throw new IllegalArgumentException(
                    "Invalid numeric field: " + field);
        }

        BigDecimal number = value.decimalValue();

        if (number.signum() <= 0
                || number.compareTo(new BigDecimal("1000000000")) > 0
                || number.stripTrailingZeros().scale() > maxScale) {

            throw new IllegalArgumentException(
                    "Numeric value outside permitted range.");
        }

        return number.stripTrailingZeros();
    }

    private long readTokenCount(JsonNode value) {
        if (!value.isIntegralNumber()
                || !value.canConvertToLong()
                || value.longValue() < 0) {

            throw new ProductSearchException(
                    "OpenAI response does not include valid usage information.");
        }

        return value.longValue();
    }

    private JsonNode readJson(String value) {
        try {
            JsonNode node = mapper.readTree(value);

            if (node == null || !node.isObject()) {
                throw new ProductSearchException(
                        "Expected structured JSON object.");
            }

            return node;
        } catch (JsonProcessingException exception) {
            throw new ProductSearchException(
                    "Unable to read structured OpenAI response.");
        }
    }
}
