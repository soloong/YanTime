package com.smartian.v2;

import com.smartian.v2.model.*;
import com.smartian.v2.utils.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Can run on a plain JDK using scripts/test-jvm.sh; no Android stubs. */
public final class ParserRegressionTest {
    private static int checks;
    static Calendar at(String value) throws Exception {
        Calendar date = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"));
        java.text.SimpleDateFormat format = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm");
        format.setTimeZone(date.getTimeZone());
        date.setTime(format.parse(value));
        return date;
    }
    static void equal(Object expected, Object actual) {
        checks++;
        if (!Objects.equals(expected, actual)) throw new AssertionError("expected " + expected + ", got " + actual);
    }
    private static String parse(String source, String now) throws Exception {
        Calendar reference = at(now);
        try (ParserTime.Scope ignored = ParserTime.at(reference)) {
            ScheduleTaskBean bean = AlarmParser.parse(source, reference);
            return bean == null ? null : DateTimeResultFilter.getClosestDateTime(bean);
        }
    }
    static void alarm(String expected, String source, String now) throws Exception {
        try { equal(expected, parse(source, now)); }
        catch (AssertionError e) { throw new AssertionError(source + " @ " + now + ": " + e.getMessage(), e); }
    }
    public static void main(String[] args) throws Exception {
        // Independent civil dates from HKO's 2026/2027 calendars.
        int[] days2026 = {5,20,4,18,5,20,5,20,5,21,5,21,7,23,7,23,7,23,8,23,7,22,7,22};
        int[] days2027 = {5,20,4,19,6,21,5,20,6,21,6,21,7,23,8,23,8,23,8,23,7,22,7,22};
        for (int i = 0; i < 24; i++) {
            equal(days2026[i], SolarTermCalendar.dayOfMonth(2026, i));
            equal(days2027[i], SolarTermCalendar.dayOfMonth(2027, i));
            String date = String.format(Locale.ROOT, "2027-%02d-%02d 09:00", i / 2 + 1, days2027[i]);
            alarm(date, "2027年" + SolarTermCalendar.NAMES[i] + "上午九点提醒我", "2026-12-03 10:30");
            alarm(date, "2027年" + SolarTermCalendar.TRADITIONAL_NAMES[i] + "上午9点提醒我", "2026-12-03 10:30");
        }
        // All built-in dates must be valid and chronological.
        try (ParserTime.Scope ignored = ParserTime.at(at("2026-01-01 00:00"))) {
            for (int y = 1901; y <= 2100; y++) {
                long previous = Long.MIN_VALUE;
                for (int t = 0; t < 24; t++) {
                    AnnualDateRule rule = new AnnualDateRule(); rule.kind = AnnualDateRule.SOLAR_TERM; rule.term = t;
                    long current = rule.dateInYear(y).getTimeInMillis();
                    if (current <= previous) throw new AssertionError("Non chronological calendar: " + y);
                    previous = current; checks++;
                }
            }
        }
        alarm("2026-04-05 09:00", "清明节上午9点提醒我", "2026-04-04 10:30");
        alarm("2027-04-05 09:00", "清明上午9点提醒我", "2026-04-06 10:30");
        alarm("2028-04-04 09:00", "清明上午9点提醒我", "2027-04-06 10:30");
        alarm("2029-04-04 09:00", "清明上午9点提醒我", "2028-04-05 10:30");
        alarm("2026-04-05 20:00", "清明晚上八点提醒我", "2026-04-05 19:59");
        alarm("2027-04-05 20:00", "清明晚上八点提醒我", "2026-04-05 20:01");
        alarm("2026-04-05 20:00", "清明晚上八点提醒我", "2026-04-05 20:00");
        alarm(null, "今年清明上午9点提醒我", "2026-04-06 10:30");
        alarm(null, "2025年清明上午9点提醒我", "2026-04-06 10:30");
        alarm("2027-04-05 09:00", "明年清明上午9点提醒我", "2026-01-01 10:30");
        alarm("2026-04-05 10:37", "清明提醒我扫墓", "2026-04-01 10:37");
        alarm("2027-04-02 09:00", "清明前三天上午9点提醒我", "2026-04-03 10:30");
        alarm("2026-12-19 20:00", "冬至前三天晚上八点提醒我", "2026-12-03 10:30");
        alarm("2026-01-05 09:00", "立春前三十天上午9点提醒我", "2025-12-03 10:30");
        alarm("2027-01-08 09:00", "冬至后十七天上午9点提醒我", "2027-01-01 10:30");
        alarm("2027-02-06 09:00", "春节上午9点提醒我", "2026-12-03 10:30");
        alarm("2027-02-05 09:00", "除夕上午9点提醒我", "2026-12-03 10:30");
        alarm("2026-09-25 09:00", "中秋节上午9点提醒我", "2026-01-01 10:30");
        alarm("2027-05-09 09:00", "母亲节上午9点提醒我", "2026-12-03 10:30");
        alarm("2027-06-20 09:00", "父亲节上午9点提醒我", "2026-12-03 10:30");
        alarm(null, "2101年清明上午9点提醒我", "2026-01-01 10:30");
        alarm(null, "清明上午9点提醒我", "2100-05-01 10:30");
        alarm("2026-01-01 10:45", "一刻后提醒我", "2026-01-01 10:30");
        alarm("2026-02-28 10:30", "一个月后提醒我", "2026-01-31 10:30");
        alarm("2026-12-04 08:35", "每个工作日早上8点35分提醒我", "2026-12-03 10:30");
        alarm("2026-12-07 08:35", "每个工作日早上8点35分提醒我", "2026-12-05 10:30");

        alarm("2026-01-03 12:30", "五十小时后提醒我", "2026-01-01 10:30");
        alarm("2026-01-02 00:30", "两小时后提醒我", "2026-01-01 22:30");
        alarm("2026-01-01 11:00", "半小时后提醒我", "2026-01-01 10:30");
        alarm("2027-04-05 09:30", "清明上午九点三十分提醒我", "2027-01-01 10:30");
        alarm("2028-04-04 09:00", "后年清明上午九点提醒我", "2026-01-01 10:30");
        ScheduleTaskBean everyTwoYears = AlarmParser.parse("每两年清明上午九点提醒我", at("2026-01-01 10:30"));
        equal("2028-04-04 09:00", DateTimeResultFilter.getClosestDateTime(everyTwoYears, at("2027-01-01 10:30")));
        ScheduleTaskBean lunarYearly = AlarmParser.parse("每年春节上午九点提醒我", at("2026-01-01 10:30"));
        equal("2027-02-06 09:00", DateTimeResultFilter.getClosestDateTime(lunarYearly, at("2026-12-03 10:30")));
        TimeZone originalZone = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            alarm("2027-04-05 09:00", "清明上午九点提醒我", "2027-01-01 10:30");
        } finally { TimeZone.setDefault(originalZone); }

        ScheduleTaskBean once = AlarmParser.parse("清明上午九点提醒我", at("2026-01-01 10:30"));
        equal(null, DateTimeResultFilter.getClosestDateTime(once, at("2026-04-06 10:30")));
        // Persisted annual rules recalculate against a later year, not a fixed Gregorian month/day.
        ScheduleTaskBean yearly;
        try (ParserTime.Scope ignored = ParserTime.at(at("2027-01-01 10:30"))) {
            yearly = AlarmParser.parse("每年清明上午9点提醒我");
            equal("2027-04-05 09:00", DateTimeResultFilter.getClosestDateTime(yearly));
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        new ObjectOutputStream(bytes).writeObject(yearly);
        ScheduleTaskBean restored = (ScheduleTaskBean) new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray())).readObject();
        try (ParserTime.Scope ignored = ParserTime.at(at("2028-01-01 10:30"))) {
            equal("2028-04-04 09:00", DateTimeResultFilter.getClosestDateTime(restored));
        }
        // Lunar conversion uses the same table both ways, including leap months and year boundaries.
        for (int y = 1901; y <= 2099; y++) for (int m = 1; m <= 12; m++) {
            LunarCalendarUtils.Lunar lunar = LunarCalendarUtils.solarToLunar(LunarCalendarUtils.lunarToSolar(y, m, 1, false));
            equal(y, lunar.lunarYear); equal(m, lunar.lunarMonth); equal(1, lunar.lunarDay); equal(false, lunar.isLeap);
        }
        ExecutorService executor = Executors.newFixedThreadPool(4);
        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < 80; i++) {
            final int year = i % 2 == 0 ? 2027 : 2028;
            futures.add(executor.submit(() -> parse("清明上午9点提醒我", year + "-01-01 10:30")));
        }
        for (int i = 0; i < futures.size(); i++) equal(i % 2 == 0 ? "2027-04-05 09:00" : "2028-04-04 09:00", futures.get(i).get());
        executor.shutdown();
        CalendarRegressionTest.run();
        SentenceRegressionTest.run();
        DiagnosticsRegressionTest.run();
        NumberRegressionTest.run();
        System.out.println("Passed " + checks + " checks");
    }
}
