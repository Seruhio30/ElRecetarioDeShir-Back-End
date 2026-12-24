package com.elrecetariodeshir.backend.shopping.search;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;

@Repository
public class ProductSearchCache {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public ProductSearchCache(JdbcTemplate jdbc) {
        this.jdbc = jdbc;

        SimpleModule module = new SimpleModule();

        module.addSerializer(Instant.class, new JsonSerializer<Instant>() {
            @Override
            public void serialize(
                    Instant value,
                    JsonGenerator generator,
                    SerializerProvider serializers) throws IOException {
                generator.writeString(value.toString());
            }
        });

        module.addDeserializer(Instant.class, new JsonDeserializer<Instant>() {
            @Override
            public Instant deserialize(
                    JsonParser parser,
                    DeserializationContext context) throws IOException {
                return Instant.parse(parser.getValueAsString());
            }
        });

        this.mapper = new ObjectMapper().registerModule(module);
    }

    public String key(ProductSearchQuery query, String model) {
        var data = mapper.createObjectNode();

        data.put("version", "1");
        data.put("market", "CR");
        data.put("model", model);
        data.put("ingredient", query.ingredientName().strip());
        data.put("notes", query.notes() == null
                ? "" : query.notes().strip());
        data.put("quantity",
                query.requiredQuantity().stripTrailingZeros().toPlainString());
        data.put("unit", query.requiredUnit().name());

        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(data.toString().getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "Unable to create product search cache key.");
        }
    }

    public Optional<ProductSearchResult> find(
            String key,
            Instant now) {

        return jdbc.query("""
                SELECT result_json
                FROM shopping_search_cache
                WHERE cache_key = ?
                  AND expires_at_epoch_ms > ?
                """,
                (rs, rowNumber) -> decode(rs.getString("result_json")),
                key,
                now.toEpochMilli())
                .stream()
                .findFirst();
    }

    public void save(
            String key,
            ProductSearchResult result,
            Instant expiresAt) {

        String json = encode(result);
        long expiration = expiresAt.toEpochMilli();

        jdbc.update("""
                INSERT INTO shopping_search_cache (
                    cache_key,
                    result_json,
                    expires_at_epoch_ms
                )
                VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    result_json = ?,
                    expires_at_epoch_ms = ?
                """,
                key, json, expiration,
                json, expiration);
    }

    private String encode(ProductSearchResult result) {
        try {
            return mapper.writeValueAsString(result);
        } catch (JsonProcessingException exception) {
            throw new ProductSearchException(
                    "Unable to store product search result.");
        }
    }

    private ProductSearchResult decode(String json) {
        try {
            return mapper.readValue(json, ProductSearchResult.class);
        } catch (JsonProcessingException exception) {
            throw new ProductSearchException(
                    "Unable to read cached product search result.");
        }
    }
}
