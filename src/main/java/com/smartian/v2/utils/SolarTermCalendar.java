package com.smartian.v2.utils;

/** Hong Kong Observatory civil dates (UTC+08:00), not the astronomical crossing instants. */
public final class SolarTermCalendar {
    private SolarTermCalendar() {}
    public static final int MIN_YEAR = 1901, MAX_YEAR = 2100;
    public static final String[] NAMES = {"小寒", "大寒", "立春", "雨水", "惊蛰", "春分", "清明", "谷雨",
            "立夏", "小满", "芒种", "夏至", "小暑", "大暑", "立秋", "处暑", "白露", "秋分",
            "寒露", "霜降", "立冬", "小雪", "大雪", "冬至"};
    public static final String[] TRADITIONAL_NAMES = {"小寒", "大寒", "立春", "雨水", "驚蟄", "春分", "清明", "穀雨",
            "立夏", "小滿", "芒種", "夏至", "小暑", "大暑", "立秋", "處暑", "白露", "秋分",
            "寒露", "霜降", "立冬", "小雪", "大雪", "冬至"};

    public static int dayOfMonth(int year, int term) {
        if (term < 0 || term >= 24) throw new AlarmParseException(com.smartian.v2.AlarmParseResult.ErrorCode.INVALID_DATE);
        if (year < MIN_YEAR || year > MAX_YEAR)
            throw new AlarmParseException(com.smartian.v2.AlarmParseResult.ErrorCode.CALENDAR_OUT_OF_RANGE);
        return Integer.parseInt(SolarTermData.DAYS[year - MIN_YEAR].substring(term * 2, term * 2 + 2));
    }
}
