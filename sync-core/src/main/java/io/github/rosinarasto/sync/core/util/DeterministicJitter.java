package io.github.rosinarasto.sync.core.util;

import java.time.Duration;

/**
 * Utility for deriving stable pseudo-random jitters from a numeric identifier.
 *
 * <p>The same identifier always produces the same offset within the supplied window,
 * which helps spread initial scheduling load without introducing runtime randomness.
 */
public final class DeterministicJitter {

    /**
     * Small odd multiplier used to spread nearby identifiers across the 64-bit space.
     */
    private static final long MIX_MULTIPLIER = 1_103_515_245L;

    /**
     * Fixed seed offset used to keep the generated offsets stable across runs.
     */
    private static final long MIX_SEED_OFFSET = 257_480_441_647L;

    private static final long UNIT_INTERVAL_BUCKETS = 1_000_000L;

    /**
     * Bit shift used by the final xor-mix step.
     */
    private static final int XOR_SHIFT = 16;

    private DeterministicJitter() {
    }

    public static Duration fromId(long id, Duration window) {
        Validation.requirePositive(id, "Identifier must be a positive number.");
        Validation.requireNonNull(window, "Jitter window must be provided.");
        if (window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("Jitter window must be a positive duration.");
        }

        long bucket = normalizedBucket(id);
        long jitterSeconds = scaleBucketToWindow(bucket, window);
        return Duration.ofSeconds(jitterSeconds);
    }

    private static long normalizedBucket(long id) {
        long mixed = id * MIX_MULTIPLIER + MIX_SEED_OFFSET;
        return Math.floorMod(mixed ^ (mixed >>> XOR_SHIFT), UNIT_INTERVAL_BUCKETS);
    }

    private static long scaleBucketToWindow(long bucket, Duration window) {
        double ratio = bucket / (double) UNIT_INTERVAL_BUCKETS;
        return (long) Math.floor(window.getSeconds() * ratio);
    }
}
