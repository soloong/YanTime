package com.smartian.v2.utils;

/** Small text operations used by the parser core, without an Android runtime. */
public final class TextSupport {
    private TextSupport() {}
    public static boolean isEmpty(CharSequence text) { return text == null || text.length() == 0; }
    public static boolean isDigitsOnly(CharSequence text) {
        if (isEmpty(text)) return false;
        for (int i = 0; i < text.length(); i++) if (!Character.isDigit(text.charAt(i))) return false;
        return true;
    }
    public static boolean equals(CharSequence a, CharSequence b) {
        return a == b || (a != null && b != null && a.toString().contentEquals(b));
    }
}
