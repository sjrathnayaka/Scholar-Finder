package com.scholarfinder.scholarship.support;

/**
 * R3 / ISP-03: error messages returned to clients must not reveal internal details.
 * Only validation messages written by us (IllegalArgumentException) are shown; anything
 * else becomes a generic message and the details stay in the server log.
 */
public final class SafeErrors {

    private static final String GENERIC = "Please check your request and try again.";

    private SafeErrors() {
    }

    public static String message(Exception e) {
        if (e instanceof IllegalArgumentException && e.getMessage() != null && e.getMessage().length() <= 200) {
            return e.getMessage();
        }
        return GENERIC;
    }
}
