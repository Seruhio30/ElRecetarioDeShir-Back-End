CREATE TABLE shopping_search_quota (
    period_key VARCHAR(16) NOT NULL,
    request_count INT NOT NULL DEFAULT 0,
    PRIMARY KEY (period_key),
    CONSTRAINT chk_shopping_search_request_count
        CHECK (request_count >= 0)
);
