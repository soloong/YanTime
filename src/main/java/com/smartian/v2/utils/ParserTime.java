package com.smartian.v2.utils;

import java.util.Calendar;
import java.util.Locale;
import java.text.SimpleDateFormat;

/** A scoped clock: one alarm parse uses one instant and one time zone. */
public final class ParserTime {
    private static final ThreadLocal<Calendar> CLOCK = new ThreadLocal<>();
    private ParserTime() {}

    public static Calendar now() {
        Calendar fixed = CLOCK.get();
        return fixed == null ? Calendar.getInstance() : (Calendar) fixed.clone();
    }

    public static long millis() { return now().getTimeInMillis(); }

    public static SimpleDateFormat format(String pattern) {
        SimpleDateFormat result = new SimpleDateFormat(pattern, Locale.ROOT);
        result.setTimeZone(now().getTimeZone());
        result.setLenient(false);
        return result;
    }

    public static Scope at(Calendar reference) {
        if (reference == null) throw new IllegalArgumentException("reference == null");
        Calendar previous = CLOCK.get();
        CLOCK.set((Calendar) reference.clone());
        return new Scope(previous);
    }

    public static final class Scope implements java.io.Closeable {
        private final Calendar previous;
        private boolean closed;
        private Scope(Calendar previous) { this.previous = previous; }
        @Override public void close() {
            if (closed) return;
            if (previous == null) CLOCK.remove(); else CLOCK.set(previous);
            closed = true;
        }
    }
}
