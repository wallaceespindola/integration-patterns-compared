package io.github.wallaceespindola.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class RetryTest {

    private final List<Duration> sleeps = new ArrayList<>();
    private final Retry retry = new Retry(4, Duration.ofMillis(100), Duration.ofSeconds(2),
            new SplittableRandom(42), sleeps::add);

    @Test
    void delayStaysUnderTheCappedExponentialCeiling() {
        for (int attempt = 0; attempt < 10; attempt++) {
            long ceiling = Math.min(2_000, 100L << attempt);
            assertTrue(retry.delay(attempt).toMillis() <= ceiling);
        }
    }

    @Test
    void succeedsAfterTransientFailures() throws Exception {
        AtomicInteger calls = new AtomicInteger();

        String result = retry.call(() -> {
            if (calls.incrementAndGet() < 3) {
                throw new IllegalStateException("503");
            }
            return "ok";
        });

        assertEquals("ok", result);
        assertEquals(2, sleeps.size());
    }

    @Test
    void givesUpAfterMaxAttempts() {
        AtomicInteger calls = new AtomicInteger();

        assertThrows(IllegalStateException.class, () -> retry.call(() -> {
            calls.incrementAndGet();
            throw new IllegalStateException("still down");
        }));
        assertEquals(4, calls.get());
        assertEquals(3, sleeps.size());
    }
}
