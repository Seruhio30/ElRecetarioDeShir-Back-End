package com.elrecetariodeshir.backend.shopping.search;

import java.time.Clock;
import java.time.Instant;
import java.util.function.Function;

import com.fasterxml.jackson.databind.JsonNode;

public final class OpenAiProductSearchProvider
        implements ProductSearchProvider {

    private final OpenAiProductSearchProperties properties;
    private final Function<JsonNode, String> transport;
    private final Clock clock;

    private final OpenAiProductSearchRequestFactory factory =
            new OpenAiProductSearchRequestFactory();

    private final OpenAiProductSearchResponseParser parser =
            new OpenAiProductSearchResponseParser();

    public OpenAiProductSearchProvider(
            OpenAiProductSearchProperties properties) {

        this(properties,
                new OpenAiResponsesTransport(properties)::send,
                Clock.systemUTC());
    }

    OpenAiProductSearchProvider(
            OpenAiProductSearchProperties properties,
            Function<JsonNode, String> transport,
            Clock clock) {

        this.properties = properties;
        this.transport = transport;
        this.clock = clock;
    }

    @Override
    public ProductSearchResult search(ProductSearchQuery query) {
        if (!properties.enabled()) {
            throw new ProductSearchException(
                    "OpenAI product search is disabled.");
        }

        String response = transport.apply(
                factory.build(query, properties));

        return parser.parse(response, Instant.now(clock));
    }
}
