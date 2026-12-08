package com.sealevel.iov.common;

/**
 * Request-scoped trace id used by the response envelope and logs.
 * The HTTP filter sets it; the exception handler reads it.
 */
public final class TraceContext {

    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private TraceContext() {
    }

    public static void set(String traceId) {
        CURRENT.set(traceId);
    }

    public static String current() {
        String value = CURRENT.get();
        return value == null || value.isBlank() ? "untraced" : value;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
