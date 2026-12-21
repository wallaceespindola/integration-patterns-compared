package io.github.wallaceespindola.integration;

import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.random.RandomGenerator;

/**
 * Retries an idempotent call with capped exponential backoff and full jitter.
 * Retry at one layer only: retries stacked at every hop multiply load during an incident.
 */
public final class Retry {

    /** Sleeps between attempts; tests pass a recorder instead of Thread::sleep. */
    @FunctionalInterface
    public interface Sleeper {
        void sleep(Duration duration) throws InterruptedException;
    }

    private final int maxAttempts;
    private final Duration base;
    private final Duration cap;
    private final RandomGenerator random;
    private final Sleeper sleeper;

    public Retry(int maxAttempts, Duration base, Duration cap, RandomGenerator random, Sleeper sleeper) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be at least 1");
        }
        this.maxAttempts = maxAttempts;
        this.base = base;
        this.cap = cap;
        this.random = random;
        this.sleeper = sleeper;
    }

    /** Full jitter: a random delay between zero and min(cap, base * 2^attempt). */
    public Duration delay(int attempt) {
        long ceiling = Math.min(cap.toMillis(), base.toMillis() << Math.min(attempt, 30));
        return Duration.ofMillis(random.nextLong(ceiling + 1));
    }

    public <T> T call(Callable<T> operation) throws Exception {
        for (int attempt = 0; ; attempt++) {
            try {
                return operation.call();
            } catch (Exception e) {
                if (attempt + 1 >= maxAttempts) {
                    throw e;
                }
                sleeper.sleep(delay(attempt));
            }
        }
    }
}
