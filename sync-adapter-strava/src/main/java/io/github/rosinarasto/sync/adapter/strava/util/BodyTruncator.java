package io.github.rosinarasto.sync.adapter.strava.util;

public final class BodyTruncator {

    public static final int DEFAULT_MAX_CHARS = 512;

    private BodyTruncator() {
    }

    public static String truncate(String body) {
        return truncate(body, DEFAULT_MAX_CHARS);
    }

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
