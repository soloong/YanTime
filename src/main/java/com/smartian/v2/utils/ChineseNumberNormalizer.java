package com.smartian.v2.utils;

import com.smartian.v2.AlarmParseResult.ErrorCode;

/** Linear conversion through 万, including colloquial single-digit endings such as 一百二. */
public final class ChineseNumberNormalizer {
    private ChineseNumberNormalizer() {}

    public static String normalize(String text) {
        if (text == null) return "";
        StringBuilder result = null;
        int position = 0;
        while (position < text.length()) {
            char ch = text.charAt(position);
            if (digit(ch) < 0 && unit(ch) == 0) {
                if (result != null) result.append(ch);
                position++;
                continue;
            }
            int start = position;
            boolean hasUnit = false, hasChinese = false;
            while (position < text.length()) {
                ch = text.charAt(position);
                int unit = unit(ch);
                if (digit(ch) < 0 && unit == 0) break;
                hasUnit |= unit != 0;
                hasChinese |= ch < '0' || ch > '9';
                position++;
            }
            if (!hasChinese) {
                if (result != null) result.append(text, start, position);
                continue;
            }
            if (result == null) { result = new StringBuilder(text.length()); result.append(text, 0, start); }
            if (hasUnit) result.append(integer(text, start, position));
            else for (int i = start; i < position; i++) result.append((char) ('0' + digit(text.charAt(i))));
        }
        return result == null ? text : result.toString();
    }

    private static long integer(String text, int start, int end) {
        long total = 0, section = 0, number = 0;
        int lastUnit = 10000;
        boolean pending = false, leadingZero = false, hadUnit = false, hadWan = false;
        for (int i = start; i < end; i++) {
            char ch = text.charAt(i);
            int value = digit(ch);
            if (value >= 0) {
                if (number == 0 && value == 0) leadingZero = true;
                number = add(multiply(number, 10), value);
                pending = true;
                continue;
            }
            int magnitude = unit(ch);
            if (magnitude == 10000) {
                if (hadWan) throw new AlarmParseException(ErrorCode.INVALID_NUMBER);
                if (section > 0 && pending) number = tail(number, lastUnit, leadingZero);
                section = add(section, pending ? number : 0);
                total = multiply(section == 0 ? 1 : section, 10000);
                section = 0; hadWan = true; lastUnit = 10000;
            } else {
                if (magnitude >= lastUnit || (pending && number == 0))
                    throw new AlarmParseException(ErrorCode.INVALID_NUMBER);
                section = add(section, multiply(pending ? number : 1, magnitude));
                lastUnit = magnitude;
            }
            number = 0; pending = false; leadingZero = false; hadUnit = true;
        }
        if (hadUnit && pending) number = tail(number, lastUnit, leadingZero);
        return add(total, add(section, number));
    }

    private static long tail(long number, int lastUnit, boolean leadingZero) {
        if (number >= lastUnit) throw new AlarmParseException(ErrorCode.INVALID_NUMBER);
        if (!leadingZero && lastUnit >= 100 && number > 0 && number < lastUnit / 10) {
            if (number >= 10) throw new AlarmParseException(ErrorCode.AMBIGUOUS_NUMBER);
            return multiply(number, lastUnit / 10);
        }
        return number;
    }

    private static long add(long a, long b) {
        if (a > Long.MAX_VALUE - b) throw new AlarmParseException(ErrorCode.INVALID_NUMBER);
        return a + b;
    }
    private static long multiply(long a, long b) {
        if (a > Long.MAX_VALUE / b) throw new AlarmParseException(ErrorCode.INVALID_NUMBER);
        return a * b;
    }
    private static int unit(char ch) {
        switch (ch) { case '十': return 10; case '百': return 100; case '千': return 1000; case '万': return 10000; default: return 0; }
    }
    private static int digit(char ch) {
        if (ch >= '0' && ch <= '9') return ch - '0';
        switch (ch) {
            case '零': case '〇': return 0;
            case '一': return 1;
            case '二': case '两': case '俩': return 2;
            case '三': case '仨': return 3;
            case '四': return 4; case '五': return 5; case '六': return 6;
            case '七': return 7; case '八': return 8; case '九': return 9;
            default: return -1;
        }
    }
}
