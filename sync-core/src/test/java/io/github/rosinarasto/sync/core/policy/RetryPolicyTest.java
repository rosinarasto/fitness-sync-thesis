package io.github.rosinarasto.sync.core.policy;

import io.github.rosinarasto.sync.core.exception.PermanentApiException;
import io.github.rosinarasto.sync.core.exception.RateLimitExceededException;
import io.github.rosinarasto.sync.core.exception.TransientApiException;
import io.github.rosinarasto.sync.core.exception.UnauthorizedException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RetryPolicyTest {

    @Test
    void shouldRetry_retryableExceptions() {
        var policy = new RetryPolicy();

        assertTrue(policy.shouldRetry(new TransientApiException("t")));
        assertTrue(policy.shouldRetry(new RateLimitExceededException("r")));

        assertFalse(policy.shouldRetry(new UnauthorizedException("u")));
        assertFalse(policy.shouldRetry(new PermanentApiException("p")));
        assertFalse(policy.shouldRetry(new Exception("e")));
    }
}
