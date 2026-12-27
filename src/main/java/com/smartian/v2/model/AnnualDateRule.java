package com.smartian.v2.model;

import com.smartian.v2.utils.LunarCalendarUtils;
import com.smartian.v2.utils.AlarmParseException;
import com.smartian.v2.AlarmParseResult.ErrorCode;
import com.smartian.v2.utils.ParserTime;
import com.smartian.v2.utils.SolarTermCalendar;
import java.io.Serializable;
import java.util.Calendar;

/** Persist this rule with the alarm; the Gregorian month/day can change each year. */
public class AnnualDateRule implements Serializable {
    public static final int SOLAR = 1, LUNAR = 2, WEEKDAY = 3, SOLAR_TERM = 4;
    public int kind;
    public int month;
    public int day;
    public int term;
    public int offsetDays;
    /** Year written in the input, or zero when the input leaves it unspecified. For lunar rules this is a lunar year. */
    public int explicitYear;
    /** Resolved year for a one-time date, or the starting year for an every-N-years rule. */
    public int anchorYear;

    public Calendar dateInYear(int year) {
        Calendar date = ParserTime.now();
        date.clear();
        date.setLenient(false);
        switch (kind) {
            case SOLAR_TERM:
                date.set(year, term / 2, SolarTermCalendar.dayOfMonth(year, term));
                break;
            case LUNAR:
                if (year < 1901 || year > 2100) throw new AlarmParseException(ErrorCode.CALENDAR_OUT_OF_RANGE);
                LunarCalendarUtils.Solar solar = LunarCalendarUtils.lunarToSolar(year, month, day, false);
                date.set(solar.solarYear, solar.solarMonth - 1, solar.solarDay);
                break;
            case WEEKDAY:
                date.set(year, month - 1, 1);
                int delta = (Calendar.SUNDAY - date.get(Calendar.DAY_OF_WEEK) + 7) % 7;
                date.add(Calendar.DAY_OF_MONTH, delta + (day - 1) * 7);
                break;
            default:
                date.set(year, month - 1, day);
        }
        date.getTimeInMillis();
        date.add(Calendar.DAY_OF_MONTH, offsetDays);
        return date;
    }

    public Calendar next(Calendar reference, String time, int intervalYears, boolean repeating) {
        if (repeating && (intervalYears < 1 || intervalYears > 10000))
            throw new AlarmParseException(ErrorCode.INVALID_REPEAT);
        if (time == null || !time.matches("[0-9]{1,2}:[0-9]{1,2}")) throw new AlarmParseException(ErrorCode.INVALID_TIME);
        String[] parts = time.split(":");
        if (parts.length != 2) throw new AlarmParseException(ErrorCode.INVALID_TIME);
        int hour = Integer.parseInt(parts[0]), minute = Integer.parseInt(parts[1]);
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59)
            throw new AlarmParseException(ErrorCode.INVALID_TIME);
        Calendar lowerBound = (Calendar) reference.clone();
        lowerBound.set(Calendar.SECOND, 0);
        lowerBound.set(Calendar.MILLISECOND, 0);
        int fixedYear = !repeating ? (explicitYear > 0 ? explicitYear : anchorYear) : 0;
        int start = fixedYear > 0 ? fixedYear
                : reference.get(Calendar.YEAR) - Math.abs(offsetDays) / 365 - 2;
        if (repeating && anchorYear > 0) start = Math.max(start, anchorYear);
        boolean tableBased = kind == SOLAR_TERM || kind == LUNAR;
        int end = fixedYear > 0 ? fixedYear : tableBased ? 2100 : reference.get(Calendar.YEAR) + 800;
        boolean validDate = false;
        for (int year = Math.max(tableBased ? 1901 : 1, start); year <= end; year++) {
            if (repeating && anchorYear > 0 && (year - anchorYear) % Math.max(1, intervalYears) != 0) continue;
            Calendar date;
            try { date = dateInYear(year); }
            catch (IllegalArgumentException unsupported) { continue; }
            validDate = true;
            date.set(Calendar.HOUR_OF_DAY, hour);
            date.set(Calendar.MINUTE, minute);
            if (!date.before(lowerBound)) {
                if (anchorYear == 0) anchorYear = year;
                return date;
            }
        }
        throw new AlarmParseException(fixedYear > 0 && validDate ? ErrorCode.PAST_TIME
                : tableBased ? ErrorCode.CALENDAR_OUT_OF_RANGE : ErrorCode.NO_FUTURE_OCCURRENCE);
    }
}
