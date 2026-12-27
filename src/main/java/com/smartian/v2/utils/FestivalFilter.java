package com.smartian.v2.utils;

import com.smartian.v2.utils.TextSupport;

import com.smartian.v2.model.AnnualDateRule;
import com.smartian.v2.model.DateTimeNode;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Created by tianweitong on 2020/3/14.
 */

public class FestivalFilter {
    private static final FestivalFilter INSTANCE = new FestivalFilter();

    private final String[][] COMMON_FESTEVL_WORDS = {
            {"3-8","妇女节","三八妇女节","38妇女","三八节"},
            {"3-7","女生节","37女神节","37女生节日","37女生节"},
            {"5-1","劳动节","51劳动节","五一劳动节","51劳动节"},
            {"5-4","青年节","54青年节","五四青年节"},
            {"6-1","儿童节","六一儿童节","61儿童节"},
            {"9-10","教师节"},
            {"10-1","国庆节","十一国庆节","11国庆节","十一国庆"},
            {"11-11","光棍节","双十一","双11"},
            {"12-12","双十二","双12"},
            {"7-1","建党节","七一建党节","71建党节","香港回归纪念日"},
            {"8-1","建军节","八一建党节","81建党节"},
            {"9-3","抗战纪念日","抗战胜利纪念日"},
            {"3-12","植树节","植树日"},
            {"3-22","节水节","节水日"},
            {"4-1","愚人节"},
            {"10-16","世界粮食日"},
            {"12-26","毛泽东纪念日","毛泽东诞辰纪念日"},
            {"3-5","周恩来纪念日","周恩来诞辰纪念日"},
            {"12-13","南京大屠杀纪念日"},
            {"12-25","耶诞节","圣诞节"},
            {"12-24","平安夜"},
            {"1-1","元旦","元旦节"}
    };

    private final  String[][] LUNAR_FESTIVAL_WORDS = {
            {"1-1","春节","正月初一"},
            {"1-15","元宵节","正月十五"},
            {"5-5","端午节","五月初五"},
            {"7-7","七夕","七夕女儿节"},
            {"7-14","中元节","鬼节"},
            {"8-15","中秋节"},
            {"2-2","龙抬头节"},
            {"9-9","重阳节"},
            {"12-8","腊八节"},
            {"12-23","腊月二十三","小年"},
            {"1^1-1","除夕"}//表示1月初1向前推进1天， 1-1^2向后推进2天

    };

    /** A festival name can contain other tokens: 清明晚上 must not also mean 明晚. */
    public static void mergeDateNodes(List<DateTimeNode> dates, List<DateTimeNode> festivals) {
        java.util.Iterator<DateTimeNode> iterator = dates.iterator();
        while (iterator.hasNext()) {
            DateTimeNode date = iterator.next();
            for (DateTimeNode festival : festivals) {
                if (date.index < festival.index + festival.text.length()
                        && date.index + date.text.length() > festival.index) {
                    iterator.remove();
                    break;
                }
            }
        }
        dates.addAll(festivals);
    }

    public static FestivalFilter getInstance() { return INSTANCE; }

    public List<DateTimeNode> getFilterDateNodes(String sourceText) {
        List<DateTimeNode> nodes = new ArrayList<>();
        if (TextSupport.isEmpty(sourceText)) return nodes;
        DateTimeNode year = DateTimeHelper.tryGetYearNode(sourceText);
        addRules(sourceText, COMMON_FESTEVL_WORDS, AnnualDateRule.SOLAR, year, nodes);
        addRules(sourceText, LUNAR_FESTIVAL_WORDS, AnnualDateRule.LUNAR, year, nodes);
        for (int i = 0; i < SolarTermCalendar.NAMES.length; i++) {
            String name = SolarTermCalendar.NAMES[i];
            String traditional = SolarTermCalendar.TRADITIONAL_NAMES[i];
            addTerm(sourceText, name, i, year, nodes);
            if (!name.equals(traditional)) addTerm(sourceText, traditional, i, year, nodes);
        }
        addWeekday(sourceText, "母亲节", 5, 2, year, nodes);
        addWeekday(sourceText, "父亲节", 6, 3, year, nodes);
        Collections.sort(nodes);
        return nodes;
    }

    private void addRules(String text, String[][] definitions, int kind, DateTimeNode year, List<DateTimeNode> nodes) {
        for (String[] row : definitions) {
            String date = row[0];
            boolean eve = date.equals("1^1-1");
            String[] parts = (eve ? "1-1" : date).split("-");
            for (int i = 1; i < row.length; i++) {
                AnnualDateRule rule = new AnnualDateRule();
                rule.kind = kind;
                rule.month = Integer.parseInt(parts[0]);
                rule.day = Integer.parseInt(parts[1]);
                rule.offsetDays = eve ? -1 : 0;
                add(text, row[i], rule, year, nodes);
            }
        }
    }

    private void addTerm(String text, String name, int term, DateTimeNode year, List<DateTimeNode> nodes) {
        AnnualDateRule rule = new AnnualDateRule();
        rule.kind = AnnualDateRule.SOLAR_TERM;
        rule.term = term;
        add(text, name, rule, year, nodes);
    }

    private void addWeekday(String text, String name, int month, int nth, DateTimeNode year, List<DateTimeNode> nodes) {
        AnnualDateRule rule = new AnnualDateRule();
        rule.kind = AnnualDateRule.WEEKDAY;
        rule.month = month;
        rule.day = nth;
        add(text, name, rule, year, nodes);
    }

    private void add(String source, String name, AnnualDateRule rule,
                     DateTimeNode year, List<DateTimeNode> nodes) {
        int index = source.lastIndexOf(name);
        if (index < 0) return;
        Matcher historical = com.smartian.v2.TextPattern.REG_EXP_PAST_REFERENCE.matcher(source);
        while (historical.find() && historical.end() <= index) {
            String qualifier = source.substring(historical.end(), index).trim();
            if (qualifier.isEmpty() || qualifier.equals("的")) return;
        }
        if (year.index >= 0) rule.explicitYear = Integer.parseInt(year.resultText);
        int end = index + name.length();
        if (end < source.length() && source.charAt(end) == '节' && !name.endsWith("节")) end++;
        Matcher offset = Pattern.compile("^(前|后)([零〇一二两三四五六七八九十百千0-9]+)天").matcher(source.substring(end));
        if (offset.find()) {
            String number = DateTimeHelper.replaceChineseNumberToArbirc(offset.group(2).replace("两", "二"));
            int days = Integer.parseInt(number);
            if (days > 366) throw new AlarmParseException(com.smartian.v2.AlarmParseResult.ErrorCode.UNSUPPORTED_OFFSET);
            rule.offsetDays += offset.group(1).equals("前") ? -days : days;
            end += offset.end();
        }
        DateTimeNode node = new DateTimeNode();
        node.index = index;
        node.text = source.substring(index, end);
        node.locatorText = year.index >= 0 ? year.text : "";
        node.annualRule = rule;
        // Initial date is only a candidate. Resolve again after combining the alarm time.
        Calendar date;
        if (rule.explicitYear > 0) date = rule.dateInYear(rule.explicitYear);
        else date = rule.next(ParserTime.now(), DateTimeHelper.getCurrentTime(), 1, false);
        rule.anchorYear = 0;
        node.resultText = ParserTime.format("yyyy-MM-dd").format(date.getTime());
        nodes.add(node);
    }
}
