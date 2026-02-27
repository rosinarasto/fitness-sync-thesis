package io.github.rosinarasto.sync.core.policy;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BackoffPolicyTest {

    @Test
    void nextDelay_exponentialAndCapped() {
        var policy = new BackoffPolicy();

        assertEquals(Duration.ofHours(1), policy.nextDelay(0));
        assertEquals(Duration.ofHours(1), policy.nextDelay(1));
        assertEquals(Duration.ofHours(2), policy.nextDelay(2));
        assertEquals(Duration.ofHours(16), policy.nextDelay(5));
        assertEquals(Duration.ofHours(24), policy.nextDelay(10));
    }
}
