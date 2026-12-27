package com.smartian.v2.utils;

import java.util.BitSet;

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

    public static void markSpan(BitSet consumed, String text, int index, String token) {
        if (token != null && index >= 0 && text.startsWith(token, index)) consumed.set(index, index + token.length());
    }

    public static String remainingText(String text, BitSet consumed, int start) {
        StringBuilder remaining = new StringBuilder();
        for (int i = start; i < text.length(); i++) {
            if (!consumed.get(i)) remaining.append(text.charAt(i));
        }
        return remaining.toString();
    }
}
