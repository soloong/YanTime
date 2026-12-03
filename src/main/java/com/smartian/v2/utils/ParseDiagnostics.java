package com.smartian.v2.utils;

import com.smartian.v2.AlarmParseResult.ErrorCode;

/** Per-invocation sink for terminal failures swallowed by the legacy nullable APIs. */
public final class ParseDiagnostics {
    private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();
    private ParseDiagnostics() {}
    public static Scope begin() { Scope scope = new Scope(CURRENT.get()); CURRENT.set(scope); return scope; }
    public static void reject(ErrorCode code) { reject(new AlarmParseException(code)); }
    public static void rejectIfAbsent(ErrorCode code) {
        Scope current = CURRENT.get();
        if (current != null && current.failure == null) reject(code);
    }
    public static void reject(IllegalArgumentException failure) {
        Scope current = CURRENT.get();
        if (current != null && failure instanceof AlarmParseException) current.failure = (AlarmParseException) failure;
    }
    public static final class Scope implements java.io.Closeable {
        private final Scope previous;
        private AlarmParseException failure;
        private boolean closed;
        private Scope(Scope previous) { this.previous = previous; }
        public AlarmParseException getFailure() { return failure; }
        @Override public void close() {
            if (closed) return;
            if (previous == null) CURRENT.remove(); else CURRENT.set(previous);
            closed = true;
        }
    }
}
