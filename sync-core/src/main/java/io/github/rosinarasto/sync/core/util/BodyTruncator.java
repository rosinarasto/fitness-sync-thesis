package io.github.rosinarasto.sync.core.util;

/**
 * Utility for truncating large strings (HTTP bodies, stacktraces, etc.) before logging or persisting.
 */
public final class BodyTruncator {

    /**
     * Default maximum number of characters kept when truncating bodies.
     */
    public static final int DEFAULT_MAX_CHARS = 512;

    private BodyTruncator() {
    }

    /**
     * Truncates the given body using {@link #DEFAULT_MAX_CHARS}.
     */
    public static String truncate(String body) {
        return truncate(body, DEFAULT_MAX_CHARS);
    }

    /**
     * Truncates the given body to at most {@code maxChars} characters.
     *
     * @param body body to truncate
     * @param maxChars maximum number of characters to keep before appending "..."
     * @return truncated body
     */
    public static String truncate(String body, int maxChars) {
        if (body == null) {
            return null;
        }
        if (maxChars <= 0) {
            return "";
        }
        if (body.length() <= maxChars) {
            return body;
        }
        return body.substring(0, maxChars) + "...";
    }
}
