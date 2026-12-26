package com.smartian.asrclock.demo;

import com.smartian.v2.AlarmParseResult;
import com.smartian.v2.AlarmParser;
import com.smartian.v2.TextPattern;
import com.smartian.v2.model.ScheduleTaskBean;
import com.smartian.v2.utils.DateTimeResultFilter;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

/** Android-independent adapter used by the screen, sample validation, and JVM tests. */
public final class DemoEngine {
    private static final Set<String> ZONES = new HashSet<>(Arrays.asList(TimeZone.getAvailableIDs()));
    private DemoEngine() {}

    public static Calendar reference(String text, String zoneId) {
        if (!ZONES.contains(zoneId)) throw new IllegalArgumentException("请选择有效时区");
        SimpleDateFormat format = format(zoneId);
        ParsePosition position = new ParsePosition(0);
        java.util.Date value = text == null ? null : format.parse(text.trim(), position);
        if (value == null || position.getIndex() != text.trim().length())
            throw new IllegalArgumentException("请输入有效基准时间，例如 2026-12-03 10:30");
        Calendar result = Calendar.getInstance(TimeZone.getTimeZone(zoneId));
        result.setTime(value);
        return result;
    }
    public static String display(Calendar reference) { return format(reference.getTimeZone().getID()).format(reference.getTime()); }
    private static SimpleDateFormat format(String zone) {
        SimpleDateFormat result = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT);
        result.setTimeZone(TimeZone.getTimeZone(zone)); result.setLenient(false);
        return result;
    }
    public static Run parse(String source, Calendar reference) {
        long started = System.nanoTime();
        AlarmParseResult parsed = AlarmParser.parseDetailed(source, reference);
        long elapsed = System.nanoTime() - started;
        String subject = parsed.isSuccess() ? DateTimeResultFilter.findSubject(source, parsed.getTask()) : "";
        List<String> upcoming = new ArrayList<>();
        if (parsed.isSuccess()) {
            upcoming.add(parsed.getNextTriggerTime());
            if (parsed.getTask().getRepeatType() != TextPattern.REPEAT_NONE) {
                Calendar cursor = (Calendar) reference.clone();
                for (int i = 1; i < 5; i++) {
                    cursor.setTime(reference(upcoming.get(upcoming.size() - 1), reference.getTimeZone().getID()).getTime());
                    cursor.add(Calendar.MINUTE, 1);
                    String next = DateTimeResultFilter.getClosestDateTime(parsed.getTask(), cursor);
                    if (next == null) break;
                    upcoming.add(next);
                }
            }
        }
        return new Run(source, display(reference), reference.getTimeZone().getID(), parsed, subject, upcoming, elapsed);
    }
    public static String repeat(ScheduleTaskBean task) {
        int interval = task.getFraquent();
        switch (task.getRepeatType()) {
            case TextPattern.REPEAT_EVERY_DAY: return interval == 1 ? "每天" : "每" + interval + "天";
            case TextPattern.REPEAT_EVERY_WORK_DAY: return interval == 1 ? "每个工作日" : "每" + interval + "个工作日";
            case TextPattern.REPEAT_WEELY: return interval == 1 ? "每周" : "每" + interval + "周";
            case TextPattern.REPEAT_MONTHLY: return interval == 1 ? "每月" : "每" + interval + "个月";
            case TextPattern.REPEAT_YEARLY: return interval == 1 ? "每年" : "每" + interval + "年";
            default: return "一次性提醒";
        }
    }
    public static final class Run {
        public final String source, reference, zone, subject;
        public final AlarmParseResult parsed;
        public final List<String> upcoming;
        public final long elapsedNanos;
        Run(String source, String reference, String zone, AlarmParseResult parsed, String subject, List<String> upcoming, long elapsed) {
            this.source = source; this.reference = reference; this.zone = zone; this.parsed = parsed;
            this.subject = subject; this.upcoming = Collections.unmodifiableList(upcoming); elapsedNanos = elapsed;
        }
        public String summary() {
            StringBuilder text = new StringBuilder("输入：").append(source).append("\n基准：").append(reference).append("\n时区：").append(zone);
            text.append("\n状态：").append(parsed.getErrorCode()).append(" · ").append(parsed.getMessage());
            if (parsed.isSuccess()) {
                text.append("\n提醒：").append(parsed.getNextTriggerTime()).append("\n主题：").append(subject)
                        .append("\n周期：").append(repeat(parsed.getTask()));
                if (parsed.getEventTime() != null) text.append("\n事件：").append(parsed.getEventTime());
                for (AlarmParseResult.Assumption fact : parsed.getAssumptions()) text.append("\n说明：").append(fact.getDescription());
                if (upcoming.size() > 1) text.append("\n后续提醒：").append(upcoming);
            }
            return text.toString();
        }
    }
}
