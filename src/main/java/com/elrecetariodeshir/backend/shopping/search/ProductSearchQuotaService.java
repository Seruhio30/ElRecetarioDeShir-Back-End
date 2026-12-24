package com.elrecetariodeshir.backend.shopping.search;

import java.time.LocalDate;
import java.time.YearMonth;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

@Service
public class ProductSearchQuotaService {

    private final JdbcTemplate jdbc;
    private final ProductSearchLimitsProperties limits;

    public ProductSearchQuotaService(
            JdbcTemplate jdbc,
            ProductSearchLimitsProperties limits) {

        this.jdbc = jdbc;
        this.limits = limits;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void reserve(LocalDate date) {
        if (limits.maxDailyRequests() == 0
                || limits.maxMonthlyRequests() == 0) {
            throw new ProductSearchException(
                    ProductSearchException.Code.DISABLED,
                    "Product search request budget is disabled.");
        }

        String monthlyKey = "M:" + YearMonth.from(date);
        String dailyKey = "D:" + date;

        reservePeriod(monthlyKey, limits.maxMonthlyRequests());
        reservePeriod(dailyKey, limits.maxDailyRequests());
    }

    private void reservePeriod(String periodKey, int maximum) {
        jdbc.update("""
                INSERT INTO shopping_search_quota (
                    period_key, request_count
                )
                VALUES (?, 0)
                ON DUPLICATE KEY UPDATE
                    request_count = request_count
                """, periodKey);

        int updated = jdbc.update("""
                UPDATE shopping_search_quota
                SET request_count = request_count + 1
                WHERE period_key = ?
                  AND request_count < ?
                """, periodKey, maximum);

        if (updated != 1) {
            throw new ProductSearchException(
                    ProductSearchException.Code.QUOTA_EXHAUSTED,
                    "Product search request limit reached.");
        }
    }
}
