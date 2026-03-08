package io.github.rosinarasto.sync.adapter.strava.service;

/**
 * Lightweight HTTP status constants & helpers for the Strava adapter.
 * <p>
 * We keep this module free of Spring Web and rely only on JDK HTTP client.
 */
public enum HttpStatusCode {

    UNAUTHORIZED(401),
    FORBIDDEN(403),
    TOO_MANY_REQUESTS(429);

    private final int code;

    HttpStatusCode(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static boolean is2xxSuccessful(int code) {
        return code >= 200 && code < 300;
    }

    public static boolean is5xxServerError(int code) {
        return code >= 500 && code < 600;
    }

    /**
     * Basic sanity check for HTTP status codes.
     * <p>
     * RFC 9110 defines status codes as 3-digit integers. In practice, servers use 100-599.
     */
    public static boolean isValidHttpStatusCode(int code) {
        return code >= 100 && code < 600;
    }
}
