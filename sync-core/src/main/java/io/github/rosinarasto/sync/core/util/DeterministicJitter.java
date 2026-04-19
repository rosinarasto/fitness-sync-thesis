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
    private static final long ID_MIX_MULTIPLIER = 1_103_515_245L;

    /**
     * 64-bit golden ratio constant commonly used in hash mixing.
     */
    private static final long GOLDEN_RATIO_INCREMENT = 0x9E3779B97F4A7C15L;

    /**
     * Bit shift used by the final xor-mix step.
     */
    private static final int FINAL_XOR_SHIFT = 33;

    private DeterministicJitter() {
    }

    public static Duration fromId(long id, Duration window) {
        Validation.requirePositive(id, "Identifier must be a positive number.");
        Validation.requireNonNull(window, "Jitter window must be provided.");
        if (window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("Jitter window must be a positive duration.");
        }

        long windowSeconds = window.getSeconds();
        long mixed = id * ID_MIX_MULTIPLIER + GOLDEN_RATIO_INCREMENT;
        long jitterSeconds = Math.floorMod(mixed ^ (mixed >>> FINAL_XOR_SHIFT), windowSeconds);
        return Duration.ofSeconds(jitterSeconds);
    }
}
