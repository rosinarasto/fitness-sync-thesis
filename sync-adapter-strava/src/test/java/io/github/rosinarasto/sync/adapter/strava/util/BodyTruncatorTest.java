package io.github.rosinarasto.sync.adapter.strava.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BodyTruncatorTest {

    @Test
    void truncate_returnsNullOnNullBody() {
        assertNull(BodyTruncator.truncate(null));
        assertNull(BodyTruncator.truncate(null, 10));
    }

    @Test
    void truncate_returnsEmptyStringWhenMaxCharsIsNonPositive() {
        assertEquals("", BodyTruncator.truncate("abc", 0));
        assertEquals("", BodyTruncator.truncate("abc", -1));
    }

    @Test
    void truncate_returnsOriginalWhenShortEnough() {
        assertEquals("abc", BodyTruncator.truncate("abc", 3));
        assertEquals("abc", BodyTruncator.truncate("abc", 10));
    }

    @Test
    void truncate_appendsEllipsisWhenTruncated() {
        assertEquals("ab...", BodyTruncator.truncate("abcdef", 2));
    }
}
