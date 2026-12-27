package com.smartian.v2;

import com.smartian.v2.utils.ParserTime;

import com.smartian.v2.utils.TextSupport;

import com.smartian.v2.model.DateTimeNode;
import com.smartian.v2.model.ScheduleTaskBean;
import com.smartian.v2.utils.DateTimeHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Created by tianweitong on 2020/3/13.
 */

public abstract class AbstractTextParser {

    private static final String QUANTITY_NUMBER = "[零〇一二两俩仨三四五六七八九十百千万0-9]+";
    private static final Pattern ABSOLUTE_CLOCK = Pattern.compile("(" + QUANTITY_NUMBER + ")点(?:过)?(" + QUANTITY_NUMBER + ")?(分|刻)?");
    private static final Pattern REMINDER_REQUEST = Pattern.compile("提醒(?:我)?|叫我|通知我");
    private static final Pattern IMMEDIATE_REMINDER = Pattern.compile("(?:现在|此刻|马上|立即)(?=\\s*(?:就)?(?:提醒|叫我|通知我))");
    private static final Pattern UNSUPPORTED_QUANTITY = Pattern.compile("(?:(?:负|-)(?:" + QUANTITY_NUMBER
            + ")|" + QUANTITY_NUMBER + "[点.]" + QUANTITY_NUMBER + ")个?(?:小时|分钟|秒|天|日|周|星期|礼拜|个月|月|刻)[之以]?后");
    private static final class OffsetRule {
        final String unit;
        final long seconds;
        final Pattern pattern;
        OffsetRule(String unit, long seconds) {
            this.unit = unit; this.seconds = seconds;
            pattern = Pattern.compile(String.format(TextPattern.WORD_NEXT_PATTERN, Pattern.quote(unit)));
        }
    }
    private static final OffsetRule[] DATE_OFFSETS = {
            new OffsetRule("天", 86400), new OffsetRule("日", 86400), new OffsetRule("号", 86400),
            new OffsetRule("周", 604800), new OffsetRule("星期", 604800), new OffsetRule("礼拜", 604800),
            new OffsetRule("个月", 0), new OffsetRule("月", 0)
    };
    private static final OffsetRule[] TIME_OFFSETS = {
            new OffsetRule("分钟", 60), new OffsetRule("秒", 1),
            new OffsetRule("小时", 3600), new OffsetRule("刻", 900)
    };

    private String sourceText;
    private String validatedQuantitySource;

    private void validateQuantity(String source) {
        if (source.equals(validatedQuantitySource)) return;
        Matcher unsupported = UNSUPPORTED_QUANTITY.matcher(source);
        if (unsupported.find()) throw new com.smartian.v2.utils.AlarmParseException(AlarmParseResult.ErrorCode.INVALID_NUMBER,
                unsupported.start(), unsupported.end());
        Matcher clock = ABSOLUTE_CLOCK.matcher(source);
        while (clock.find()) {
            int hour = quantity(DateTimeHelper.replaceChineseNumberToArbirc(clock.group(1)));
            int minute = clock.group(2) == null ? 0 : quantity(DateTimeHelper.replaceChineseNumberToArbirc(clock.group(2)));
            boolean quarter = "刻".equals(clock.group(3));
            if (hour > 24 || (hour == 24 && minute != 0) || (quarter ? minute < 1 || minute > 3 : minute > 59))
                throw new com.smartian.v2.utils.AlarmParseException(AlarmParseResult.ErrorCode.INVALID_TIME, clock.start(), clock.end());
        }
        validatedQuantitySource = source;
    }
    private String repeatText;
    private int repeatTextIndex;

    public AbstractTextParser(String sourceText, String repeatText, int repeatTextIndex) {
        super();
        this.sourceText = sourceText;
        this.repeatText = repeatText;
        this.repeatTextIndex = repeatTextIndex;
    }

    public int getRepeatTextIndex() {
        return repeatTextIndex;
    }

    public String getRepeatText() {
        return repeatText;
    }

    public String getSourceText() {
        return sourceText;
    }

    public abstract ScheduleTaskBean getScheduleTaskBean();

    public abstract boolean isValid();

    public abstract String getDateTimeFormat();


    protected List<DateTimeNode> parseDate(String sourceText) {

        final List<DateTimeNode> dateTimeNodes = new ArrayList<>();
        validateQuantity(sourceText);

        // Hide the calendar fields inside past expressions from year/month inference.
        Matcher historical = TextPattern.REG_EXP_PAST_REFERENCE.matcher(sourceText);
        String dateSource = sourceText;
        if (historical.find()) {
            StringBuilder calendarSource = new StringBuilder(sourceText);
            do {
                for (int i = historical.start(); i < historical.end(); i++) calendarSource.setCharAt(i, ' ');
            } while (historical.find());
            dateSource = calendarSource.toString();
        }
        dateTimeNodes.addAll(com.smartian.v2.utils.CalendarDateParser.parse(dateSource));
        Matcher matcher;

        matcher = TextPattern.REG_EXP_TODAY.matcher(sourceText);
        while (matcher.find()) {
            DateTimeNode dateTimeNode = new DateTimeNode();
            String group = matcher.group();
            String resultText = DateTimeHelper.getToday();
            dateTimeNode.text = group;
            dateTimeNode.index = matcher.start();
            dateTimeNode.resultText = resultText;

            dateTimeNodes.add(dateTimeNode);
        }

        matcher = TextPattern.REG_EXP_TOMORROW.matcher(sourceText);
        while (matcher.find()) {
            DateTimeNode dateTimeNode = new DateTimeNode();
            String group = matcher.group();
            String resultText = DateTimeHelper.getTomorrow();
            dateTimeNode.text = group;
            dateTimeNode.index = matcher.start();
            dateTimeNode.resultText = resultText;

            dateTimeNodes.add(dateTimeNode);
        }

        matcher = TextPattern.REG_EXP_TOMORROW_TOMORROW.matcher(sourceText);
        while (matcher.find()) {
            DateTimeNode dateTimeNode = new DateTimeNode();
            String group = matcher.group();
            String resultText = DateTimeHelper.getTomorrowTomorrow();
            dateTimeNode.text = group;
            dateTimeNode.index = matcher.start();
            dateTimeNode.resultText = resultText;

            dateTimeNodes.add(dateTimeNode);
        }
        for (OffsetRule rule : DATE_OFFSETS) {
            String unitName = rule.unit;
            long unitValue = rule.seconds;
            matcher = rule.pattern.matcher(dateSource);
            while (matcher.find()) {
                String numStr = DateTimeHelper.replaceChineseNumberToArbirc(matcher.group());

                String number = DateTimeHelper.readFirstNumber(numStr);
                if (!TextSupport.isDigitsOnly(number)) continue;

                long timeVal = quantity(number);
                Calendar relative = ParserTime.now();
                if (TextPattern.WORD_MONTH.equals(unitName) || TextPattern.WORD_MONTH_UNIT.equals(unitName)) {
                    relative.add(Calendar.MONTH, (int) timeVal);
                } else {
                    long days = timeVal * (unitValue / 86400);
                    if (days > Integer.MAX_VALUE) throw new com.smartian.v2.utils.AlarmParseException(AlarmParseResult.ErrorCode.INVALID_NUMBER);
                    relative.add(Calendar.DAY_OF_MONTH, (int) days);
                }
                long weektime = relative.getTimeInMillis();

                DateTimeNode dateTimeNode = new DateTimeNode();
                String group = matcher.group();
                dateTimeNode.text = group;
                dateTimeNode.index = matcher.start();
                dateTimeNode.resultText = ParserTime.format("yyyy-MM-dd").format(weektime);

                dateTimeNodes.add(dateTimeNode);
            }
        }

        matcher = TextPattern.REG_EXP_QUALIFIED_WEEK_DATE.matcher(dateSource);
        while (matcher.find()) {
            String group = matcher.group();
            if (TextSupport.isEmpty(group)) continue;

            String dayOfWeek = String.valueOf(group.charAt(group.length() - 1));

            if (dayOfWeek.equals(TextPattern.WORD_DAY) || dayOfWeek.equals(TextPattern.WORD_DAY_ALIAS_2)) {
                dayOfWeek = "7";
            }
            if (dayOfWeek.equals(TextPattern.WORD_END_ALIAS)) {
                dayOfWeek = "6";
            }

            for (int i = 0; i < TextPattern.CHINESE_WORD_NUMBER.length; i++) {
                if (dayOfWeek.equals(TextPattern.CHINESE_WORD_NUMBER[i])) {
                    dayOfWeek = String.valueOf(i);
                }
            }

            String weekDay = DateTimeHelper.readFirstNumber(dayOfWeek);
            if (TextSupport.isEmpty(weekDay) || !TextSupport.isDigitsOnly(weekDay)) continue;

            String qualifier = matcher.group(1);
            String date = qualifier == null ? DateTimeHelper.makeWeekToDate(weekDay)
                    : DateTimeHelper.makeWeekToDate(weekDay, qualifier.startsWith("下下") ? 2 : qualifier.startsWith("下") ? 1 : 0);

            DateTimeNode dateTimeNode = new DateTimeNode();
            dateTimeNode.text = group;
            dateTimeNode.index = matcher.start();
            dateTimeNode.resultText = date;

            dateTimeNodes.add(dateTimeNode);
        }
        matcher = TextPattern.REG_EXP_PAST_REFERENCE.matcher(sourceText);
        while (matcher.find()) {
            if (pastDateInSubject(sourceText, matcher.start(), dateTimeNodes)) continue;
            String text = matcher.group();
            Calendar past = ParserTime.now();
            if (text.startsWith("上") && text.contains("月")) {
                past.add(Calendar.MONTH, -1);
            } else if (text.startsWith("上") && !text.startsWith("上一年")) {
                past.add(Calendar.DAY_OF_MONTH, -7);
            } else if (text.startsWith("去年") || text.startsWith("前年") || text.startsWith("上一年")) {
                past.add(Calendar.YEAR, text.startsWith("前年") ? -2 : -1);
            } else {
                past.add(Calendar.DAY_OF_MONTH, text.startsWith("大前") ? -3 : text.startsWith("前") ? -2 : -1);
            }
            DateTimeNode node = new DateTimeNode();
            node.text = text;
            node.index = matcher.start();
            node.resultText = ParserTime.format("yyyy-MM-dd").format(past.getTime());
            dateTimeNodes.add(node);
        }
        return dateTimeNodes;
    }

    /** Keep historical subject context after an already established reminder time. */
    private static boolean pastDateInSubject(String source, int index, List<DateTimeNode> dates) {
        Matcher request = REMINDER_REQUEST.matcher(source);
        if (!request.find() || request.end() >= index) return false;
        String subjectPrefix = source.substring(request.end(), index).trim();
        if (subjectPrefix.isEmpty() || subjectPrefix.equals("在") || subjectPrefix.equals("到")) return false;
        for (DateTimeNode date : dates) if (date.index < index) return true;
        Matcher clock = ABSOLUTE_CLOCK.matcher(source);
        Matcher colonClock = TextPattern.REG_EXP_TIME.matcher(source);
        if ((clock.find() && clock.start() < request.start())
                || (colonClock.find() && colonClock.start() < request.start())) return true;
        String prefix = source.substring(0, request.start());
        if (IMMEDIATE_REMINDER.matcher(source).find()) return true;
        for (OffsetRule rule : TIME_OFFSETS) if (rule.pattern.matcher(prefix).find()) return true;
        return false;
    }


    protected void locatorTimeNode(List<DateTimeNode> timeNodes, List<DateTimeNode> locatorNodes) {
        for (int i = 0; i < timeNodes.size(); i++) {
            DateTimeNode dateTimeNode = timeNodes.get(i);
            if (dateTimeNode.relativeDate != null) continue;
            for (int j = locatorNodes.size() - 1; j >= 0; j--) {
                DateTimeNode locator = locatorNodes.get(j);
                if (locator.index < dateTimeNode.index) {
                    handleTimeLocator(locator, dateTimeNode);
                    break;
                }
            }
        }

        if (timeNodes.size() != 0 || locatorNodes.size() == 0) return;
        String textTime = null;
        DateTimeNode lastLocator = locatorNodes.get(locatorNodes.size() - 1);
        Calendar calendar = ParserTime.now();
        int hour = calendar.get(Calendar.HOUR_OF_DAY);
        int minute = calendar.get(Calendar.MINUTE);

        for (int i = 0; i < TextPattern.TIME_APM_LOCATOR.length; i++) {
            String[] locatorTexts = TextPattern.TIME_APM_LOCATOR[i];
            for (int j = 0; j < locatorTexts.length; j++) {
                if (!locatorTexts[j].equals(lastLocator.text)) {
                    continue;
                }

                if (i == 0) {
                    if (hour < 8) {
                        textTime = String.format("%s:%s", hour, minute);
                    } else {
                        textTime = "1:00";
                    }
                } else if (i == 1) {
                    if (hour > 7 && hour < 12) {
                        textTime = String.format("%s:%s", hour, minute);
                    } else {
                        textTime = "8:00";
                    }
                } else if (i == 2) {
                    textTime = "12:00";
                } else if (i == 3) {
                    if (hour > 12 && hour < 20) {
                        textTime = String.format("%s:%s", hour, minute);
                    } else {
                        textTime = "14:00";
                    }
                } else {
                    if (hour > 19) {
                        textTime = String.format("%s:%s", hour, minute);
                    } else {
                        textTime = "20:00";
                    }
                }

            }
        }

        if (TextSupport.isEmpty(textTime)) return;

        DateTimeNode dateTimeNode = new DateTimeNode();
        dateTimeNode.text = lastLocator.text;
        dateTimeNode.origin = DateTimeNode.Origin.PERIOD_DEFAULT;
        dateTimeNode.index = lastLocator.index;
        dateTimeNode.resultText = textTime;
        dateTimeNode.locatorText = lastLocator.text;
        dateTimeNode.type = DateTimeNode.TYPE_TIME;

        timeNodes.add(dateTimeNode);

    }

    //"凌晨"; #小于8点
    // "上午|早上|早晨|晌午|今早|明早|早餐时间"; 8-12
    // "中午"; 12
    // "下午|午后";13-19
    //"晚上|傍晚|今夜|今晚|明晚"; 20

    protected void handleTimeLocator(DateTimeNode locator, DateTimeNode dateTimeNode) {

        String text = locator.text;
        String hour = DateTimeHelper.readPrevNumberAtFlag(dateTimeNode.resultText, ":");
        String minutes = DateTimeHelper.readNextNumberAtFlag(dateTimeNode.resultText, ":");

        for (int i = 0; i < TextPattern.TIME_APM_LOCATOR.length; i++) {
            String[] locatorTexts = TextPattern.TIME_APM_LOCATOR[i];
            for (int j = 0; j < locatorTexts.length; j++) {

                if (!text.equals(locatorTexts[j])) {
                    continue;
                }

                dateTimeNode.locatorText = locatorTexts[j];

                if (i == 0) {
                    if (!TextSupport.isEmpty(hour)) {
                        int hourNum = DateTimeHelper.getIntegerValue(hour);
                        if (hourNum > 12) {
                            hour = String.format("%s", hourNum - 12);
                        }
                    } else if (TextSupport.isEmpty(hour) && TextSupport.isEmpty(minutes)) {
                        hour = "1";
                        minutes = "0";
                    }
                } else if (i == 1) {
                    if (!TextSupport.isEmpty(hour)) {
                        int hourNum = DateTimeHelper.getIntegerValue(hour);
                        if (hourNum >= 20) {
                            hour = "8";
                        }
                    } else if (TextSupport.isEmpty(hour) && TextSupport.isEmpty(minutes)) {
                        hour = "8";
                        minutes = "0";
                    }
                } else if (i == 2) {
                    if (TextSupport.isEmpty(hour) && TextSupport.isEmpty(minutes)) {
                        hour = "12";
                        minutes = "0";
                    } else if (!TextSupport.isEmpty(hour)) {
                        int hourNum = DateTimeHelper.getIntegerValue(hour);
                        if (hourNum <= 3) {
                            hour = String.format("%s", (hourNum + 12));
                            ;
                        }
                    }
                } else if (i == 3) {
                    if (!TextSupport.isEmpty(hour)) {
                        int hourNum = DateTimeHelper.getIntegerValue(hour);
                        if (hourNum < 12) {
                            hour = String.format("%s", hourNum + 12);
                        }
                    } else if (TextSupport.isEmpty(hour) && TextSupport.isEmpty(minutes)) {
                        hour = "14";
                        minutes = "0";
                    }
                } else {
                    if (!TextSupport.isEmpty(hour)) {
                        int hourNum = DateTimeHelper.getIntegerValue(hour);
                        if (hourNum < 12) {
                            hour = String.format("%s", hourNum + 12);
                        }
                    } else if (TextSupport.isEmpty(hour) && TextSupport.isEmpty(minutes)) {
                        hour = "20";
                        minutes = "0";
                    }
                }

            }

        }
        dateTimeNode.resultText = String.format("%s:%s", hour, minutes);
    }

    protected List<DateTimeNode> parseTimeLocator(String text) {

        List<DateTimeNode> dateTimeNodes = new ArrayList<>();
        if (TextSupport.isEmpty(text)) return dateTimeNodes;

        for (int i = 0; i < TextPattern.TIME_APM_LOCATOR.length; i++) {

            String[] locators = TextPattern.TIME_APM_LOCATOR[i];
            for (int j = 0; j < locators.length; j++) {
                String locator = locators[j];
                for (int index = text.indexOf(locator); index >= 0; index = text.indexOf(locator, index + locator.length())) {
                    if (locator.equals("下午") && text.startsWith("下午茶", index)) continue;
                    DateTimeNode dateTimeNode = new DateTimeNode();
                    dateTimeNode.text = locator;
                    dateTimeNode.index = index;
                    dateTimeNode.resultText = "";
                    dateTimeNode.type = DateTimeNode.TYPE_LOCATOR;
                    dateTimeNodes.add(dateTimeNode);
                }
            }
        }

        return dateTimeNodes;
    }

    public List<DateTimeNode> parseTime(String sourceText) {
        validateQuantity(sourceText);
        final List<DateTimeNode> dateTimeNodes = new ArrayList<>();
        Matcher immediate = IMMEDIATE_REMINDER.matcher(sourceText);
        while (immediate.find()) {
            DateTimeNode node = new DateTimeNode();
            node.text = immediate.group();
            node.index = immediate.start();
            node.type = DateTimeNode.TYPE_TIME;
            node.resultText = DateTimeHelper.getCurrentTime();
            node.relativeDate = DateTimeHelper.getToday();
            dateTimeNodes.add(node);
        }
        Matcher matcher = TextPattern.REG_EXP_TIME_1.matcher(sourceText);

        while (matcher.find()) {
            String group = matcher.group();
            String resultText = DateTimeHelper.timeNumberToNumber(group);

            if (TextSupport.isEmpty(resultText)) continue;

            DateTimeNode dateTimeNode = new DateTimeNode();
            dateTimeNode.text = group;
            dateTimeNode.index = matcher.start();
            dateTimeNode.resultText = resultText;
            dateTimeNode.type = DateTimeNode.TYPE_TIME;

            dateTimeNodes.add(dateTimeNode);

        }

        matcher = TextPattern.REG_EXP_TIME_2.matcher(sourceText);
        while (matcher.find()) {
            String group = matcher.group();
            String resultText = DateTimeHelper.timeNumberToNumber(group);
            if (TextSupport.isEmpty(resultText)) continue;

            DateTimeNode dateTimeNode = new DateTimeNode();
            dateTimeNode.text = group;
            dateTimeNode.index = matcher.start();
            dateTimeNode.resultText = resultText;
            dateTimeNode.type = DateTimeNode.TYPE_TIME;

            dateTimeNodes.add(dateTimeNode);

        }

        matcher = TextPattern.REG_EXP_TIME_3.matcher(sourceText);
        while (matcher.find()) {

            String group = matcher.group();
            String resultText = DateTimeHelper.fourPiceTimeNumberToNumber(group);
            if (TextSupport.isEmpty(resultText)) continue;

            DateTimeNode dateTimeNode = new DateTimeNode();
            dateTimeNode.text = group;
            dateTimeNode.index = matcher.start();
            dateTimeNode.resultText = resultText;

            dateTimeNode.type = DateTimeNode.TYPE_TIME;

            dateTimeNodes.add(dateTimeNode);

        }
        matcher = TextPattern.REG_EXP_TIME_4.matcher(sourceText);
        while (matcher.find()) {

            String group = matcher.group();
            String resultText = DateTimeHelper.fourPiceTimeNumberToNumber(group);
            if (TextSupport.isEmpty(resultText)) continue;

            DateTimeNode dateTimeNode = new DateTimeNode();
            dateTimeNode.text = group;
            dateTimeNode.index = matcher.start();
            dateTimeNode.resultText = resultText;
            dateTimeNode.type = DateTimeNode.TYPE_TIME;

            dateTimeNodes.add(dateTimeNode);
        }
        matcher = TextPattern.REG_EXP_TIME_5.matcher(sourceText);
        while (matcher.find()) {

            String group = matcher.group();
            String resultText = DateTimeHelper.entireTimeNumberToNumber(group);
            if (TextSupport.isEmpty(resultText)) continue;

            DateTimeNode dateTimeNode = new DateTimeNode();
            dateTimeNode.text = group;
            dateTimeNode.index = matcher.start();
            dateTimeNode.resultText = resultText;
            dateTimeNode.type = DateTimeNode.TYPE_TIME;
            dateTimeNodes.add(dateTimeNode);
        }

        matcher = TextPattern.REG_EXP_TIME.matcher(sourceText);
        while (matcher.find()) {
            String group = matcher.group();
            if (TextSupport.isEmpty(group)) continue;
            DateTimeNode dateTimeNode = new DateTimeNode();
            dateTimeNode.text = group;
            dateTimeNode.index = matcher.start();
            dateTimeNode.resultText = group;
            dateTimeNode.type = DateTimeNode.TYPE_TIME;
            dateTimeNodes.add(dateTimeNode);
        }

        SimpleDateFormat sdf = ParserTime.format("HH:mm");
        for (OffsetRule rule : TIME_OFFSETS) {
            long unitValue = rule.seconds;
            matcher = rule.pattern.matcher(sourceText);
            while (matcher.find()) {
                String numStr = DateTimeHelper.replaceChineseNumberToArbirc(matcher.group());

                long weektime;
                if (numStr.startsWith(TextPattern.WORD_TIME_MINUTE_HALE) || numStr.startsWith(TextPattern.WORD_TIME_HOUR_HALE)) {
                    weektime = ParserTime.millis() + unitValue * 500L;
                } else {
                    String number = DateTimeHelper.readFirstNumber(numStr);
                    if (!TextSupport.isDigitsOnly(number)) continue;

                    int timeVal = quantity(number);
                    weektime = ParserTime.millis() + timeVal * unitValue * 1000;
                }

                DateTimeNode dateTimeNode = new DateTimeNode();
                String group = matcher.group();
                dateTimeNode.text = group;
                dateTimeNode.index = matcher.start();
                dateTimeNode.resultText = sdf.format(weektime);
                dateTimeNode.relativeDate = ParserTime.format("yyyy-MM-dd").format(weektime);

                dateTimeNode.type = DateTimeNode.TYPE_TIME;
                dateTimeNodes.add(dateTimeNode);
            }
        }
        return dateTimeNodes;
    }


    private static int quantity(String number) {
        try { return Integer.parseInt(number); }
        catch (NumberFormatException invalid) {
            throw new com.smartian.v2.utils.AlarmParseException(AlarmParseResult.ErrorCode.INVALID_NUMBER);
        }
    }

    public int parseFrequent() {
        String repeatText = getRepeatText();

        if (TextPattern.REG_EXP_EVERY_EXECLUDE.matcher(repeatText).find())
            throw new com.smartian.v2.utils.AlarmParseException(AlarmParseResult.ErrorCode.INVALID_REPEAT);
        String replaceText = DateTimeHelper.replaceChineseNumberToArbirc(repeatText);
        if (TextSupport.isEmpty(replaceText)) return -1;
        String number = DateTimeHelper.readFirstNumber(replaceText);
        int integerValue = DateTimeHelper.getIntegerValue(number);
        if (TextSupport.isEmpty(number)) return 1;
        if (integerValue <= 0) throw new com.smartian.v2.utils.AlarmParseException(com.smartian.v2.AlarmParseResult.ErrorCode.INVALID_REPEAT);
        return integerValue;
    }


    public List<DateTimeNode> getParseDate() {
        String sourceText = getSourceText();
        List<DateTimeNode> dateTimeNodes = parseDate(sourceText);
        if (dateTimeNodes != null) {
            Collections.sort(dateTimeNodes);
        }

        return dateTimeNodes;
    }

    public List<DateTimeNode> getParseTime() {
        List<DateTimeNode> dtns = new ArrayList<>();
        String sourceText = getSourceText();
        List<DateTimeNode> timeNodes = parseTime(sourceText);
        List<DateTimeNode> locatorNodes = parseTimeLocator(sourceText);

        if (timeNodes != null) {
            Collections.sort(timeNodes);
        }
        if (locatorNodes != null) {
            Collections.sort(locatorNodes);
        }

        if (locatorNodes != null) {
            locatorTimeNode(timeNodes, locatorNodes);
        }

        if (timeNodes != null) {
            dtns.addAll(timeNodes);
        }
        return dtns;
    }

}
