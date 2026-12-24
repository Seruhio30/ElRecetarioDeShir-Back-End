CREATE TABLE shopping_search_cache (
    cache_key CHAR(64) NOT NULL,
    result_json JSON NOT NULL,
    expires_at_epoch_ms BIGINT NOT NULL,
    PRIMARY KEY (cache_key),
    INDEX idx_shopping_search_cache_expiration (
        expires_at_epoch_ms
    )
);
