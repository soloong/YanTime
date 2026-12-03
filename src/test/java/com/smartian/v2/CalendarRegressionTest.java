package com.smartian.v2;

import com.smartian.v2.model.ScheduleTaskBean;
import com.smartian.v2.utils.DateTimeResultFilter;
import java.io.*;
import static com.smartian.v2.ParserRegressionTest.*;

/** Ordinary calendar dates and persisted recurrence semantics. */
public final class CalendarRegressionTest {
    private static void later(ScheduleTaskBean task, String reference, String expected) throws Exception {
        equal(expected, DateTimeResultFilter.getClosestDateTime(task, at(reference)));
    }
    public static void run() throws Exception {
        alarm("2026-06-01 09:00", "6月1日上午九点提醒我", "2026-05-31 10:30");
        alarm("2026-06-01 09:00", "六月一日上午九点提醒我", "2026-05-31 10:30");
        alarm("2026-12-03 20:00", "12月3日晚上八点提醒我", "2026-12-03 10:30");
        alarm("2027-12-03 09:00", "12月3日上午九点提醒我", "2026-12-03 10:30");
        alarm(null, "今年12月3日上午九点提醒我", "2026-12-03 10:30");
        alarm(null, "2026年4月31日上午九点提醒我", "2026-01-01 10:30");
        alarm(null, "4月31日上午九点提醒我", "2026-01-01 10:30");
        alarm(null, "2027年2月29日上午九点提醒我", "2026-01-01 10:30");
        alarm("2028-02-29 09:00", "2月29日上午九点提醒我", "2026-01-01 10:30");
        alarm("2027-12-03 09:00", "明年12月3日上午九点提醒我", "2026-12-03 10:30");
        alarm("2027-01-01 09:00", "下个月1日上午九点提醒我", "2026-12-31 10:30");
        alarm(null, "本月1日上午九点提醒我", "2026-12-31 10:30");
        alarm("2027-02-01 09:00", "下下个月1日上午九点提醒我", "2026-12-31 10:30");
        alarm("2026-12-03 10:30", "12月3日提醒我", "2026-12-03 10:30");
        alarm("2026-12-03 20:00", "今天晚上八点提醒我", "2026-12-03 10:30");
        alarm(null, "今天上午九点提醒我", "2026-12-03 10:30");
        alarm("2026-12-04 15:00", "明天下午三点提醒我", "2026-12-03 10:30");

        alarm("2026-03-31 09:00", "每月31号上午九点提醒我", "2026-02-01 10:30");
        alarm("2026-03-31 09:00", "每月三十一号上午九点提醒我", "2026-02-01 10:30");
        alarm("2026-12-05 09:00", "每月5号上午九点提醒我", "2026-12-05 08:00");
        alarm("2027-01-05 09:00", "每月5号上午九点提醒我", "2026-12-05 10:30");
        alarm("2027-01-05 09:00", "每月5号上午九点提醒我", "2026-12-31 10:30");
        alarm("2026-03-29 09:00", "每月29号上午九点提醒我", "2026-02-01 10:30");
        alarm("2028-02-29 09:00", "每月29号上午九点提醒我", "2028-02-01 10:30");
        alarm(null, "每月32号上午九点提醒我", "2026-01-01 10:30");
        alarm("2028-02-29 09:00", "每年2月29日上午九点提醒我", "2026-01-01 10:30");
        alarm("2026-12-05 09:00", "每隔两天上午九点提醒我", "2026-12-03 10:30");
        alarm("2026-12-17 09:00", "每隔两周星期四上午九点提醒我", "2026-12-03 10:30");
        alarm("2027-03-31 09:00", "每三个月31号上午九点提醒我", "2026-12-31 10:30");

        ScheduleTaskBean daily = AlarmParser.parse("每隔两天上午九点提醒我", at("2026-12-03 08:00"));
        later(daily, "2026-12-04 08:00", "2026-12-05 09:00");
        later(daily, "2026-12-05 10:30", "2026-12-07 09:00");
        ScheduleTaskBean weekly = AlarmParser.parse("每隔两周星期四上午九点提醒我", at("2026-12-03 08:00"));
        later(weekly, "2026-12-10 08:00", "2026-12-17 09:00");
        later(weekly, "2027-01-01 08:00", "2027-01-14 09:00");
        ScheduleTaskBean monthly = AlarmParser.parse("每两个月31号上午九点提醒我", at("2026-12-01 08:00"));
        later(monthly, "2027-01-01 08:00", "2027-08-31 09:00");
        later(monthly, "2027-09-01 08:00", "2027-10-31 09:00");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        new ObjectOutputStream(bytes).writeObject(monthly);
        ScheduleTaskBean restored = (ScheduleTaskBean) new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray())).readObject();
        later(restored, "2027-01-01 08:00", "2027-08-31 09:00");

        equal(Constants.REPEAT_CUSTOM, DateTimeResultFilter.getScheduleTaskRepeatType(daily));
        equal(Constants.REPEAT_EVERY_TWO_WEEKS, DateTimeResultFilter.getScheduleTaskRepeatType(weekly));
        equal(Constants.REPEAT_CUSTOM, DateTimeResultFilter.getScheduleTaskRepeatType(monthly));
        alarm("2028-06-01 09:00", "每两年6月1日上午九点提醒我", "2026-07-01 10:30");
        alarm("2028-04-04 09:00", "每两年清明上午九点提醒我", "2026-05-01 10:30");
        alarm(null, "每0天上午九点提醒我", "2026-12-03 10:30");
        alarm(null, "每0年清明上午九点提醒我", "2026-12-03 10:30");
        alarm("2104-02-29 09:00", "每年2月29日上午九点提醒我", "2099-03-01 10:30");
        alarm("2104-02-29 09:00", "2月29日上午九点提醒我", "2099-03-01 10:30");
        // A java.time oracle checks all monthly days across leap years and missing dates.
        for (int day = 1; day <= 31; day++) {
            ScheduleTaskBean task = AlarmParser.parse("每月" + day + "号上午九点提醒我", at("2026-01-01 08:00"));
            for (int offset = 0; offset < 36; offset++) {
                java.time.LocalDateTime reference = java.time.LocalDateTime.of(2026, 1, 1, 10, 30).plusMonths(offset);
                java.time.YearMonth period = java.time.YearMonth.from(reference);
                java.time.LocalDateTime expected = null;
                while (expected == null) {
                    if (day <= period.lengthOfMonth()) {
                        java.time.LocalDateTime candidate = period.atDay(day).atTime(9, 0);
                        if (!candidate.isBefore(reference)) expected = candidate;
                    }
                    period = period.plusMonths(1);
                }
                java.time.format.DateTimeFormatter output = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
                later(task, output.format(reference), output.format(expected));
            }
        }
        // Invalid legacy result fields must fail, rather than becoming January 1970 or today's alarm.
        ScheduleTaskBean invalid = new ScheduleTaskBean();
        invalid.setRepeatType(TextPattern.REPEAT_MONTHLY); invalid.setFraquent(1);
        invalid.setDateTimeFormat("dd HH:mm"); invalid.setDateTime("32 09:00");
        later(invalid, "2026-01-01 08:00", null);
        invalid.setDateTime("31 25:00"); later(invalid, "2026-01-01 08:00", null);
        invalid.setDateTime(null); later(invalid, "2026-01-01 08:00", null);
    }
}
