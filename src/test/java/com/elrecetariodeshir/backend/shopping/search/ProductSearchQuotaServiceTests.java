package com.elrecetariodeshir.backend.shopping.search;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import com.elrecetariodeshir.backend.testsupport.DatabaseIntegrationTest;

@DatabaseIntegrationTest
@TestPropertySource(properties = {
        "app.shopping.search.max-daily-requests=2",
        "app.shopping.search.max-monthly-requests=3",
        "app.shopping.search.cache-hours=24"
})
class ProductSearchQuotaServiceTests {

    @Autowired
    private ProductSearchQuotaService quota;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    @AfterEach
    void cleanTestPeriods() {
        jdbc.update("""
                DELETE FROM shopping_search_quota
                WHERE period_key LIKE 'M:2099-%'
                   OR period_key LIKE 'D:2099-%'
                """);
    }

    private int count(String key) {
        return jdbc.queryForObject("""
                SELECT COALESCE(MAX(request_count), 0)
                FROM shopping_search_quota
                WHERE period_key = ?
                """, Integer.class, key);
    }

    @Test
    void respectsDailyLimitAndRollsBackMonthlyIncrement() {
        LocalDate date = LocalDate.of(2099, 1, 10);

        quota.reserve(date);
        quota.reserve(date);

        assertThatThrownBy(() -> quota.reserve(date))
                .isInstanceOf(ProductSearchException.class);

        assertThat(count("D:2099-01-10")).isEqualTo(2);
        assertThat(count("M:2099-01")).isEqualTo(2);
    }

    @Test
    void respectsMonthlyLimitAcrossDifferentDays() {
        quota.reserve(LocalDate.of(2099, 2, 10));
        quota.reserve(LocalDate.of(2099, 2, 10));
        quota.reserve(LocalDate.of(2099, 2, 11));

        assertThatThrownBy(() ->
                quota.reserve(LocalDate.of(2099, 2, 12)))
                .isInstanceOf(ProductSearchException.class);

        assertThat(count("M:2099-02")).isEqualTo(3);
        assertThat(count("D:2099-02-12")).isZero();
    }

    @Test
    void doesNotExceedLimitDuringConcurrentRequests() throws Exception {
        LocalDate date = LocalDate.of(2099, 3, 10);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<Boolean>> results = new ArrayList<>();

        try (var executor = Executors.newFixedThreadPool(6)) {
            for (int i = 0; i < 6; i++) {
                results.add(executor.submit(() -> {
                    start.await();

                    try {
                        quota.reserve(date);
                        return true;
                    } catch (ProductSearchException exception) {
                        return false;
                    }
                }));
            }

            start.countDown();

            int accepted = 0;

            for (Future<Boolean> result : results) {
                if (result.get(30, TimeUnit.SECONDS)) {
                    accepted++;
                }
            }

            assertThat(accepted).isEqualTo(2);
        }

        assertThat(count("D:2099-03-10")).isEqualTo(2);
        assertThat(count("M:2099-03")).isEqualTo(2);
    }

    @Test
    void disabledQuotaNeverReservesDatabaseRequests() {
        JdbcTemplate mockedJdbc = mock(JdbcTemplate.class);

        var disabled = new ProductSearchQuotaService(
                mockedJdbc,
                new ProductSearchLimitsProperties(0, 0, 24));

        assertThatThrownBy(() ->
                disabled.reserve(LocalDate.of(2099, 4, 10)))
                .isInstanceOf(ProductSearchException.class);

        verifyNoInteractions(mockedJdbc);
    }
}
