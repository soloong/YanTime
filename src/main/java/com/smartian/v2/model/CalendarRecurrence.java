package com.smartian.v2.model;

import com.smartian.v2.TextPattern;
import com.smartian.v2.utils.AlarmParseException;
import com.smartian.v2.AlarmParseResult.ErrorCode;
import com.smartian.v2.utils.ParserTime;
import java.io.Serializable;
import java.text.ParsePosition;
import java.util.Calendar;
import java.util.Date;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Stable calendar periods: invalid dates are skipped without moving the recurrence anchor. */
public class CalendarRecurrence implements Serializable {
    private static final long serialVersionUID = 1L;
    public int repeatType;
    public int interval;
    public int hour;
    public int minute;
    public int day;
    public int month;
    public int anchorYear;
    public int anchorMonth;
    public int anchorDay;

    public static CalendarRecurrence from(ScheduleTaskBean task, Calendar reference) {
        CalendarRecurrence rule = new CalendarRecurrence();
        rule.repeatType = task.getRepeatType();
        rule.interval = task.getFraquent();
        if (rule.interval < 1 || rule.interval > 10000) throw new AlarmParseException(ErrorCode.INVALID_REPEAT);
        String value = task.getDateTime();
        if (value == null) throw new AlarmParseException(ErrorCode.INVALID_TIME);
        Matcher time = Pattern.compile("(?:^| )(\\d{1,2}):(\\d{1,2})$").matcher(value);
        if (!time.find()) throw new AlarmParseException(ErrorCode.INVALID_TIME);
        rule.hour = Integer.parseInt(time.group(1));
        rule.minute = Integer.parseInt(time.group(2));
        if (rule.hour > 23 || rule.minute > 59) throw new AlarmParseException(ErrorCode.INVALID_TIME);
        Calendar anchor = (Calendar) reference.clone();
        switch (rule.repeatType) {
            case TextPattern.REPEAT_EVERY_DAY:
            case TextPattern.REPEAT_EVERY_WORK_DAY:
                break;
            case TextPattern.REPEAT_WEELY:
                ParsePosition position = new ParsePosition(0);
                Date parsed = ParserTime.format("E HH:mm").parse(value, position);
                if (parsed == null || position.getIndex() != value.length()) throw new AlarmParseException(ErrorCode.INVALID_DATE);
                Calendar weekday = (Calendar) reference.clone();
                weekday.setTime(parsed);
                int delta = (weekday.get(Calendar.DAY_OF_WEEK) - anchor.get(Calendar.DAY_OF_WEEK) + 7) % 7;
                anchor.add(Calendar.DAY_OF_MONTH, delta);
                break;
            case TextPattern.REPEAT_MONTHLY:
                String[] monthly = value.split(" ");
                if (monthly.length != 2) throw new AlarmParseException(ErrorCode.INVALID_DATE);
                rule.day = Integer.parseInt(monthly[0]);
                if (rule.day < 1 || rule.day > 31) throw new AlarmParseException(ErrorCode.INVALID_DATE);
                anchor.set(Calendar.DAY_OF_MONTH, 1);
                break;
            case TextPattern.REPEAT_YEARLY:
                Matcher yearly = Pattern.compile("^(\\d{1,2})-(\\d{1,2}) ").matcher(value);
                if (!yearly.find()) throw new AlarmParseException(ErrorCode.INVALID_DATE);
                rule.month = Integer.parseInt(yearly.group(1));
                rule.day = Integer.parseInt(yearly.group(2));
                Calendar valid = (Calendar) reference.clone();
                valid.clear(); valid.setLenient(false);
                valid.set(2000, rule.month - 1, rule.day);
                valid.getTimeInMillis();
                anchor.set(Calendar.DAY_OF_MONTH, 1);
                anchor.set(Calendar.MONTH, Calendar.JANUARY);
                break;
            default: throw new AlarmParseException(ErrorCode.INVALID_REPEAT);
        }
        rule.anchorYear = anchor.get(Calendar.YEAR);
        rule.anchorMonth = anchor.get(Calendar.MONTH);
        rule.anchorDay = anchor.get(Calendar.DAY_OF_MONTH);
        return rule;
    }

    public Calendar next(Calendar reference) {
        if (interval < 1 || interval > 10000) throw new AlarmParseException(ErrorCode.INVALID_REPEAT);
        Calendar lower = (Calendar) reference.clone();
        lower.set(Calendar.SECOND, 0); lower.set(Calendar.MILLISECOND, 0);
        Calendar period = (Calendar) reference.clone();
        period.clear();
        period.set(anchorYear, anchorMonth, anchorDay);
        // Two Gregorian 400-year cycles cover all month/day and leap-year patterns.
        int finalYear = Math.max(anchorYear, lower.get(Calendar.YEAR)) + 800;
        while (period.get(Calendar.YEAR) <= finalYear) {
            Calendar candidate = (Calendar) period.clone();
            candidate.setLenient(false);
            if (repeatType == TextPattern.REPEAT_MONTHLY) candidate.set(Calendar.DAY_OF_MONTH, day);
            if (repeatType == TextPattern.REPEAT_YEARLY) {
                candidate.set(Calendar.MONTH, month - 1);
                candidate.set(Calendar.DAY_OF_MONTH, day);
            }
            candidate.set(Calendar.HOUR_OF_DAY, hour);
            candidate.set(Calendar.MINUTE, minute);
            try {
                candidate.getTimeInMillis();
                if ((repeatType != TextPattern.REPEAT_EVERY_WORK_DAY || isWeekday(candidate))
                        && !candidate.before(lower)) return candidate;
            } catch (IllegalArgumentException nonexistentDate) {
                // Skip invalid calendar dates and nonexistent local times, preserving the period anchor.
            }
            switch (repeatType) {
                case TextPattern.REPEAT_EVERY_DAY: period.add(Calendar.DAY_OF_MONTH, interval); break;
                case TextPattern.REPEAT_EVERY_WORK_DAY:
                    int remaining = interval;
                    do {
                        period.add(Calendar.DAY_OF_MONTH, 1);
                        if (isWeekday(period)) remaining--;
                    } while (remaining > 0);
                    break;
                case TextPattern.REPEAT_WEELY: period.add(Calendar.DAY_OF_MONTH, interval * 7); break;
                case TextPattern.REPEAT_MONTHLY: period.add(Calendar.MONTH, interval); break;
                case TextPattern.REPEAT_YEARLY: period.add(Calendar.YEAR, interval); break;
                default: throw new AlarmParseException(ErrorCode.INVALID_REPEAT);
            }
        }
        throw new AlarmParseException(ErrorCode.NO_FUTURE_OCCURRENCE);
    }

    private static boolean isWeekday(Calendar date) {
        int weekday = date.get(Calendar.DAY_OF_WEEK);
        return weekday != Calendar.SATURDAY && weekday != Calendar.SUNDAY;
    }
}
