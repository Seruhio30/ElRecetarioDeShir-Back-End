package com.elrecetariodeshir.backend.shopping.search;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import com.fasterxml.jackson.databind.JsonNode;

public final class OpenAiResponsesTransport {

    private static final URI ENDPOINT =
            URI.create("https://api.openai.com/v1/responses");

    private final OpenAiProductSearchProperties properties;

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    public OpenAiResponsesTransport(
            OpenAiProductSearchProperties properties) {
        this.properties = properties;
    }

    public String send(JsonNode payload) {
        if (!properties.enabled()) {
            throw new ProductSearchException(
                    "OpenAI product search is disabled.");
        }

        HttpRequest request = HttpRequest.newBuilder(ENDPOINT)
                .timeout(Duration.ofSeconds(properties.timeoutSeconds()))
                .header("Authorization", "Bearer " + properties.apiKey())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build();

        try {
            HttpResponse<String> response = client.send(
                    request,
                    HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                throw new ProductSearchException(
                        "OpenAI returned HTTP " + response.statusCode());
            }

            if (response.body().length() > 2000000) {
                throw new ProductSearchException(
                        "OpenAI response exceeds the permitted size.");
            }

            return response.body();

        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ProductSearchException(
                    "OpenAI request was interrupted.");
        } catch (IOException exception) {
            throw new ProductSearchException(
                    "Unable to complete OpenAI request.");
        }
    }
}
