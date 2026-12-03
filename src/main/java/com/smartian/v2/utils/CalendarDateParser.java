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
    private static final String NUMBER = "[零〇一二两三四五六七八九十百0-9]+";
    private static final Pattern DATE = Pattern.compile("(?:(今年|本年|明年|后年|下一年|下下年|"
            + NUMBER + "年))?(" + NUMBER + ")月(" + NUMBER + ")(?:日|号)?");
    private static final Pattern RELATIVE_MONTH = Pattern.compile("(本月|这月|这个月|下月|下个月|下下月|下下个月)("
            + NUMBER + ")(?:日|号)?");
    private CalendarDateParser() {}

    public static List<DateTimeNode> parse(String source) {
        List<DateTimeNode> nodes = new ArrayList<>();
        Matcher dates = DATE.matcher(source);
        while (dates.find()) {
            AnnualDateRule rule = new AnnualDateRule();
            rule.kind = AnnualDateRule.SOLAR;
            rule.month = number(dates.group(2));
            rule.day = number(dates.group(3));
            rule.explicitYear = year(dates.group(1));
            // A leap year validates the largest possible day for each month.
            rule.dateInYear(rule.explicitYear > 0 ? rule.explicitYear : 2000);
            DateTimeNode node = node(dates);
            node.annualRule = rule;
            Calendar date = rule.explicitYear > 0 ? rule.dateInYear(rule.explicitYear)
                    : rule.next(ParserTime.now(), DateTimeHelper.getCurrentTime(), 1, false);
            rule.anchorYear = 0;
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
            node.resultText = ParserTime.format("yyyy-MM-dd").format(date.getTime());
            nodes.add(node);
        }
        return nodes;
    }

    private static DateTimeNode node(Matcher matcher) {
        DateTimeNode node = new DateTimeNode();
        node.text = matcher.group();
        node.index = matcher.start();
        return node;
    }

    private static int number(String text) {
        return Integer.parseInt(DateTimeHelper.replaceChineseNumberToArbirc(text));
    }

    private static int year(String text) {
        if (text == null) return 0;
        int current = ParserTime.now().get(Calendar.YEAR);
        if (text.equals("今年") || text.equals("本年")) return current;
        if (text.equals("明年") || text.equals("下一年")) return current + 1;
        if (text.equals("后年") || text.equals("下下年")) return current + 2;
        int value = number(text.substring(0, text.length() - 1));
        return value < 100 ? current / 100 * 100 + value : value;
    }
}
