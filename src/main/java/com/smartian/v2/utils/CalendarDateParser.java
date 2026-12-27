package com.smartian.v2.utils;

import com.smartian.v2.model.AnnualDateRule;
import com.smartian.v2.model.DateTimeNode;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Recognize calendar fields without inferring a year before the alarm time is known. */
public final class CalendarDateParser {
    private static final String NUMBER = "[零〇一二两俩仨三四五六七八九十百千万0-9]+";
    private static final Pattern DATE = Pattern.compile("(?:(今年|本年|明年|后年|下一年|下下年|"
            + NUMBER + "\\s*年)\\s*)?(" + NUMBER + ")\\s*月\\s*(" + NUMBER + ")(?:\\s*[日号])?"
            + "|(?<![0-9./-])(?:(\\d{4})\\s*([/-])\\s*|(?=\\d{1,2}\\s*/))"
            + "(\\d{1,2})\\s*([/-])\\s*(\\d{1,2})(?![0-9./-])");
    private static final Pattern RELATIVE_MONTH = Pattern.compile("(本月|这月|这个月|下月|下个月|下下月|下下个月)("
            + NUMBER + ")(?:日|号)?");
    private CalendarDateParser() {}

    public static List<DateTimeNode> parse(String source) {
        List<DateTimeNode> nodes = new ArrayList<>();
        Matcher dates = DATE.matcher(maskRepeatYears(source));
        while (dates.find()) {
            AnnualDateRule rule = new AnnualDateRule();
            rule.kind = AnnualDateRule.SOLAR;
            boolean chineseDate = dates.group(2) != null;
            if (dates.group(5) != null && !dates.group(5).equals(dates.group(7))) {
                throw new AlarmParseException(com.smartian.v2.AlarmParseResult.ErrorCode.INVALID_DATE, dates.start(), dates.end());
            }
            rule.month = number(dates.group(chineseDate ? 2 : 6));
            rule.day = number(dates.group(chineseDate ? 3 : 8));
            String numericYear = dates.group(4);
            rule.explicitYear = chineseDate ? year(dates.group(1))
                    : numericYear == null ? 0 : Integer.parseInt(numericYear);
            if (numericYear != null && rule.explicitYear == 0) {
                throw new AlarmParseException(com.smartian.v2.AlarmParseResult.ErrorCode.INVALID_DATE, dates.start(), dates.end());
            }
            // A leap year validates the largest possible day for each month.
            try { rule.dateInYear(rule.explicitYear > 0 ? rule.explicitYear : 2000); }
            catch (IllegalArgumentException invalid) {
                com.smartian.v2.AlarmParseResult.ErrorCode code = invalid instanceof AlarmParseException
                        ? ((AlarmParseException) invalid).code : com.smartian.v2.AlarmParseResult.ErrorCode.INVALID_DATE;
                throw new AlarmParseException(code, dates.start(), dates.end());
            }
            DateTimeNode node = node(dates);
            node.annualRule = rule;
            Calendar reference = ParserTime.now();
            int year = rule.explicitYear > 0 ? rule.explicitYear : reference.get(Calendar.YEAR);
            Calendar date;
            try {
                date = rule.dateInYear(year);
                // For a one-shot month/day, a valid date belongs to the reference year.
                if (rule.explicitYear == 0) rule.anchorYear = year;
            } catch (IllegalArgumentException missingThisYear) {
                // A yearless February 29 can still identify the next valid leap day.
                date = rule.next(reference, DateTimeHelper.getCurrentTime(), 1, false);
                rule.anchorYear = 0;
            }
            node.resultText = ParserTime.format("yyyy-MM-dd").format(date.getTime());
            nodes.add(node);
        }
        Matcher relative = RELATIVE_MONTH.matcher(source);
        while (relative.find()) {
            Calendar date = ParserTime.now();
            date.set(Calendar.DAY_OF_MONTH, 1);
            String prefix = relative.group(1);
            date.add(Calendar.MONTH, prefix.startsWith("下下") ? 2 : prefix.startsWith("下") ? 1 : 0);
            date.setLenient(false);
            date.set(Calendar.DAY_OF_MONTH, number(relative.group(2)));
            DateTimeNode node = node(relative);
            try { node.resultText = ParserTime.format("yyyy-MM-dd").format(date.getTime()); }
            catch (IllegalArgumentException invalid) {
                throw new AlarmParseException(com.smartian.v2.AlarmParseResult.ErrorCode.INVALID_DATE, relative.start(), relative.end());
            }
            nodes.add(node);
        }
        return nodes;
    }

    /** An interval such as 每四年 is not an explicit calendar year. Preserve source offsets. */
    static String maskRepeatYears(String source) {
        StringBuilder masked = new StringBuilder(source);
        Matcher repeated = com.smartian.v2.TextPattern.REG_EXP_YEAR.matcher(source);
        while (repeated.find()) for (int i = repeated.start(); i < repeated.end(); i++) masked.setCharAt(i, ' ');
        return masked.toString();
    }

    private static DateTimeNode node(Matcher matcher) {
        DateTimeNode node = new DateTimeNode();
        node.text = matcher.group();
        node.index = matcher.start();
        return node;
    }

    private static int number(String text) {
        try { return Integer.parseInt(DateTimeHelper.replaceChineseNumberToArbirc(text)); }
        catch (NumberFormatException invalid) { throw new AlarmParseException(com.smartian.v2.AlarmParseResult.ErrorCode.INVALID_DATE); }
    }

    private static int year(String text) {
        if (text == null) return 0;
        int current = ParserTime.now().get(Calendar.YEAR);
        if (text.equals("今年") || text.equals("本年")) return current;
        if (text.equals("明年") || text.equals("下一年")) return current + 1;
        if (text.equals("后年") || text.equals("下下年")) return current + 2;
        int value = number(text.substring(0, text.length() - 1).trim());
        return value < 100 ? current / 100 * 100 + value : value;
    }
}
