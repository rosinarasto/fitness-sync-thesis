package io.github.rosinarasto.sync.core.util;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeterministicJitterTest {

    @Test
    void fromId_returnsStableOffsetWithinWindow() {
        Duration window = Duration.ofHours(24);

        Duration first = DeterministicJitter.fromId(7L, window);
        Duration second = DeterministicJitter.fromId(7L, window);

        assertEquals(first, second);
        assertTrue(!first.isNegative());
        assertTrue(first.compareTo(window) < 0);
    }

    @Test
    void fromId_spreadsDifferentIdentifiers() {
        Duration window = Duration.ofHours(24);

        Duration athleteSeven = DeterministicJitter.fromId(7L, window);
        Duration athleteEight = DeterministicJitter.fromId(8L, window);

        assertNotEquals(athleteSeven, athleteEight);
    }
}
