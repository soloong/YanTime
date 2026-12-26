package com.smartian.v2;

import com.smartian.v2.impl.DefaultTextParser;
import com.smartian.v2.utils.AlarmParseException;
import com.smartian.v2.AlarmParseResult.ErrorCode;
import com.smartian.v2.AlarmParseResult.Assumption;
import com.smartian.v2.model.AnnualDateRule;
import com.smartian.v2.model.DateTimeNode;
import com.smartian.v2.model.ReminderRelation;
import com.smartian.v2.model.ScheduleTaskBean;
import com.smartian.v2.utils.DateTimeHelper;
import com.smartian.v2.utils.DateTimeResultFilter;
import com.smartian.v2.utils.FestivalFilter;
import com.smartian.v2.utils.ParserTime;
import com.smartian.v2.utils.TextSupport;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Clause-local time frames, followed by explicit reminder/correction relations. */
final class SentenceTextParser extends AbstractTextParser {
    private static final String NUMBER = "[零〇一二两俩仨三四五六七八九十百千万0-9]+";
    private static final Pattern REQUEST = Pattern.compile("提醒(?:我)?|叫我|通知我");
    private static final String REPLACEMENT = "(?=\\s*(?:" + NUMBER + "|" + TextPattern.REG_EXP_PAST_DAY.pattern()
            + "|今天|明天|后天|今年|明年|后年|本月|下个?月|下下个?月|周|星期|礼拜|上午|下午|晚上|凌晨|中午|早上|" + solarTerms() + "|春节|元旦|中秋节|端午节|国庆节|劳动节))";
    private static final String CHANGE = "不对|(?:改成|改为|换成|而是)" + REPLACEMENT;
    private static final Pattern CORRECTION = Pattern.compile(CHANGE);
    private static final Pattern ADVANCE_INTENT = Pattern.compile("提前\\s*(?:负|-|半|" + NUMBER + ")");
    private static final Pattern SEPARATOR = Pattern.compile("[，,。；;！？!?\\n]+|" + CHANGE + "|(?=提前\\s*(?:负|-|半|" + NUMBER + "))");
    private static final Pattern CLOCK = Pattern.compile(NUMBER + "点|[0-9]{1,2}:[0-9]{1,2}");
    private static final Pattern PUNCTUATION = Pattern.compile("[，,。；;！？!?\\n]");
    private static final Pattern TRAILING_DURATION = Pattern.compile("^\\s*(?:半|" + NUMBER + "(?:秒|分|时|小时|分钟|天|日|刻))");
    private static final Pattern PERIOD = Pattern.compile("凌晨|早上|上午|中午|下午|晚上|傍晚|明晚|明早|今晚");
    private static final String AMOUNT = "(?:" + NUMBER + "个?半|" + NUMBER + "|半)个?";
    private static final String DURATION_UNIT = "小时半|小时|分钟|分|天|日|刻钟|刻";
    private static final Pattern LEAD = Pattern.compile("提前\\s*((?:" + AMOUNT + "(?:" + DURATION_UNIT + ")\\s*)+)");
    private static final Pattern UNIT = Pattern.compile("(" + AMOUNT + ")(" + DURATION_UNIT + ")");
    private static final Pattern DAY = Pattern.compile("(" + NUMBER + ")(日|号)");
    private ScheduleTaskBean result;
    private boolean parsed;

    SentenceTextParser(String source) { super(source, null, -1); }

    static boolean needsComposition(String source) {
        if (source == null) return false;
        return CORRECTION.matcher(source).find() || ADVANCE_INTENT.matcher(source).find()
                || (REQUEST.matcher(source).find() && (PUNCTUATION.matcher(source).find()
                || multiple(CLOCK, source) || multiple(PERIOD, source) || multiple(DAY, source)));
    }

    @Override public ScheduleTaskBean getScheduleTaskBean() {
        if (!parsed) {
            parsed = true;
            try { result = compose(); }
            catch (IllegalArgumentException invalid) { com.smartian.v2.utils.ParseDiagnostics.reject(invalid); result = null; }
        }
        return result;
    }
    @Override public boolean isValid() { return getScheduleTaskBean() != null; }
    @Override public String getDateTimeFormat() {
        ScheduleTaskBean task = getScheduleTaskBean();
        return task == null ? "yyyy-MM-dd HH:mm" : task.getDateTimeFormat();
    }

    private ScheduleTaskBean compose() {
        String source = getSourceText();
        Frame context = null, target = null;
        boolean correcting = false;
        int start = 0;
        Matcher separators = SEPARATOR.matcher(source);
        List<Piece> pieces = new ArrayList<>();
        while (separators.find()) {
            if (separators.start() > start) pieces.add(new Piece(source.substring(start, separators.start()), start, correcting));
            if (separators.group().matches("不对|改成|改为|换成|而是")) correcting = true;
            else if (separators.start() > start) correcting = false;
            start = separators.end();
        }
        if (start < source.length()) pieces.add(new Piece(source.substring(start), start, correcting));
        else if (correcting) throw new AlarmParseException(ErrorCode.MISSING_CORRECTION);
        for (Piece piece : splitInline(pieces)) {
            Frame frame;
            try { frame = extract(piece); }
            catch (AlarmParseException failure) { throw rebase(failure, piece.index); }
            boolean ownDate = frame.date != null || frame.day != 0;
            boolean ownTime = frame.time != null;
            if (frame.correcting && !ownDate && !ownTime && frame.lead == null)
                throw new AlarmParseException(ErrorCode.MISSING_CORRECTION);
            Frame previous = context;
            if (frame.lead != null && ownTime && previous != null && previous.explicitClock)
                throw new AlarmParseException(ErrorCode.AMBIGUOUS_TIME);
            if (previous != null && frame.correcting && ownTime && !frame.explicitClock
                    && frame.period != null && previous.explicitClock) {
                DateTimeNode originalClock = best(new Extractor(previous.time.text).getParseTime());
                frame.time = originalClock == null ? copy(previous.time) : originalClock;
                frame.time.index = previous.time.index;
                frame.time.locatorText = null;
                frame.explicitClock = true;
            }
            if (previous != null) {
                frame.corrected = frame.correcting || previous.corrected;
                frame.inheritedContext = (frame.date == null && previous.date != null)
                        || (frame.time == null && previous.time != null)
                        || (frame.period == null && previous.period != null)
                        || (frame.repeat == null && previous.repeat != null);
                if (frame.time == null) frame.explicitClock = previous.explicitClock;
                if (frame.request && !frame.correcting && previous.explicitClock) frame.eventContext = previous;
                if (frame.date == null) { frame.date = copy(previous.date); frame.inferredYear = previous.inferredYear; }
                if (frame.time == null) frame.time = copy(previous.time);
                if (frame.period == null) frame.period = previous.period;
                if (frame.repeat == null) frame.repeat = previous.repeat;
                if (TextSupport.isEmpty(frame.subject)) frame.subject = previous.subject;
            }
            if (frame.day != 0) bindDay(frame, previous);
            if (ownTime && frame.period != null && TextSupport.isEmpty(frame.time.locatorText)) {
                DateTimeNode locator = new DateTimeNode(); locator.text = frame.period;
                new Extractor("").applyPeriod(locator, frame.time);
            }
            if (previous != null && ownTime && !ownDate && !frame.correcting && frame.lead == null && frame.date == null) {
                // A reminder time inherits the event's date, rather than independently moving to tomorrow.
                ScheduleTaskBean event = build(previous, ParserTime.now());
                String eventDate = DateTimeResultFilter.getClosestDateTime(event);
                if (eventDate != null) frame.date = fixedDate(eventDate.substring(0, 10));
            }
            if (frame.lead != null && !ownDate && !ownTime && previous == null)
                throw new AlarmParseException(ErrorCode.MISSING_EVENT);
            boolean temporal = ownDate || ownTime || frame.lead != null;
            if (frame.request || frame.lead != null || frame.correcting) {
                if (target != null && !frame.correcting
                        && !(frame.lead != null && !ownDate && !ownTime && previous == target))
                    throw new AlarmParseException(ErrorCode.MULTIPLE_REMINDERS);
                if (frame.date == null && frame.time == null) throw new AlarmParseException(ErrorCode.NO_TIME);
                target = frame;
            }
            if (temporal && !frame.request && !frame.correcting && target != null && TextSupport.isEmpty(target.subject)) {
                target.subject = frame.subject;
                if (frame.explicitClock) target.eventContext = frame;
            }
            if (temporal) context = frame;
        }
        if (target == null) target = context;
        if (target == null) return null;
        Calendar reference = ParserTime.now();
        ScheduleTaskBean task;
        if (target.lead == null) {
            task = build(target, reference);
            if (target.eventContext != null) {
                task.setEventDateTime(DateTimeResultFilter.getClosestDateTime(build(target.eventContext, reference), reference));
            }
        } else {
            Calendar cutoff = target.lead.eventCutoff(reference);
            ScheduleTaskBean event = build(target, cutoff);
            String nextEvent = DateTimeResultFilter.getClosestDateTime(event, cutoff);
            if (nextEvent == null) return null;
            target.lead.event = event;
            task = new ScheduleTaskBean();
            task.setFraquent(event.getFraquent());
            task.setRepeatType(event.getRepeatType());
            task.setRepeatText(event.getRepeatText());
            task.setDateTimeNodes(new ArrayList<>(event.getDateTimeNodes()));
            task.setReminderRelation(target.lead);
            task.setEventDateTime(nextEvent);
            task.setDateTimeFormat("yyyy-MM-dd HH:mm");
            task.setDateTime(DateTimeResultFilter.getClosestDateTime(task, reference));
        }
        task.setSourceText(source);
        task.setSubjectText(cleanSubject(target.subject));
        if (target.inheritedContext) task.addAssumption(Assumption.CONTEXT_INHERITED);
        if (target.corrected) task.addAssumption(Assumption.TIME_CORRECTED);
        if (target.inferredYear) task.addAssumption(Assumption.INFERRED_YEAR);
        return DateTimeResultFilter.getClosestDateTime(task, reference) == null ? null : task;
    }

    private static String solarTerms() {
        StringBuilder names = new StringBuilder();
        for (String[] terms : new String[][] {com.smartian.v2.utils.SolarTermCalendar.NAMES,
                com.smartian.v2.utils.SolarTermCalendar.TRADITIONAL_NAMES}) {
            for (String term : terms) { if (names.length() > 0) names.append('|'); names.append(Pattern.quote(term)); }
        }
        return names.toString();
    }

    private static boolean multiple(Pattern pattern, String source) {
        Matcher matcher = pattern.matcher(source);
        return matcher.find() && matcher.find();
    }

    /** ASR often omits punctuation: split at the second temporal frame near the reminder verb. */
    private List<Piece> splitInline(List<Piece> pieces) {
        List<Piece> result = new ArrayList<>();
        for (Piece piece : pieces) {
            try {
                if (!REQUEST.matcher(piece.text).find() || ADVANCE_INTENT.matcher(piece.text).find()) {
                    result.add(piece); continue;
                }
                Extractor extractor = new Extractor(piece.text);
                List<DateTimeNode> times = distinct(extractor.getParseTime());
                List<DateTimeNode> dates = extractor.getParseDate();
                FestivalFilter.mergeDateNodes(dates, FestivalFilter.getInstance().getFilterDateNodes(piece.text));
                dates = distinct(dates);
                int boundary = -1, previousEnd = -1;
                if (times.size() > 1) {
                    DateTimeNode last = times.get(times.size() - 1), previous = times.get(times.size() - 2);
                    boundary = last.index; previousEnd = previous.index + previous.text.length();
                    for (DateTimeNode date : dates) if (date.index >= previousEnd && date.index < boundary) boundary = date.index;
                    Matcher day = DAY.matcher(piece.text);
                    while (day.find()) if (day.start() >= previousEnd && day.start() < boundary) boundary = day.start();
                    Matcher period = PERIOD.matcher(piece.text);
                    while (period.find()) if (period.start() >= previousEnd && period.start() < boundary) boundary = period.start();
                } else if (dates.size() > 1) {
                    boundary = dates.get(dates.size() - 1).index;
                } else {
                    Matcher periods = PERIOD.matcher(piece.text);
                    int count = 0;
                    while (periods.find()) { count++; if (count > 1) boundary = periods.start(); }
                    if (dates.size() == 1) {
                        Matcher days = DAY.matcher(piece.text);
                        int end = dates.get(0).index + dates.get(0).text.length();
                        while (days.find()) if (days.start() >= end && (boundary < 0 || days.start() < boundary)) boundary = days.start();
                    }
                }
                if (boundary > 0) {
                    result.add(new Piece(piece.text.substring(0, boundary), piece.index, piece.correcting));
                    result.add(new Piece(piece.text.substring(boundary), piece.index + boundary, piece.correcting));
                } else result.add(piece);
            } catch (AlarmParseException failure) { throw rebase(failure, piece.index); }
        }
        return result;
    }

    private static AlarmParseException rebase(AlarmParseException failure, int index) {
        return failure.start < 0 ? failure : new AlarmParseException(failure.code, failure.start + index, failure.end + index);
    }

    private static List<DateTimeNode> distinct(List<DateTimeNode> nodes) {
        Collections.sort(nodes);
        List<DateTimeNode> result = new ArrayList<>();
        for (DateTimeNode node : nodes) {
            if (!result.isEmpty()) {
                DateTimeNode last = result.get(result.size() - 1);
                if (node.index < last.index + last.text.length()) {
                    if (node.index == last.index && node.text.length() > last.text.length()) result.set(result.size() - 1, node);
                    continue;
                }
            }
            result.add(node);
        }
        return result;
    }

    private Frame extract(Piece piece) {
        Frame frame = new Frame();
        frame.correcting = piece.correcting;
        frame.corrected = piece.correcting;
        String text = piece.text;
        Matcher lead = LEAD.matcher(text);
        if (lead.find()) {
            frame.lead = lead(lead.group(1));
            if (TRAILING_DURATION.matcher(text.substring(lead.end())).find())
                throw new AlarmParseException(ErrorCode.UNSUPPORTED_OFFSET);
            text = text.substring(0, lead.start()) + spaces(lead.end() - lead.start()) + text.substring(lead.end());
            if (LEAD.matcher(text).find()) throw new AlarmParseException(ErrorCode.AMBIGUOUS_TIME);
        }
        if (ADVANCE_INTENT.matcher(text).find()) throw new AlarmParseException(ErrorCode.UNSUPPORTED_OFFSET);
        Extractor extractor = new Extractor(text);
        List<DateTimeNode> dates = extractor.getParseDate();
        FestivalFilter.mergeDateNodes(dates, FestivalFilter.getInstance().getFilterDateNodes(text));
        List<DateTimeNode> times = extractor.getParseTime();
        TextParserFactory.RepeatInfo repeat = TextParserFactory.getRepeatInfo(text);
        List<DateTimeNode> all = new ArrayList<>(dates); all.addAll(times);
        all = com.smartian.v2.filters.TextParserInterceptorManager.dispatchIntercept(extractor, repeat.repeatType, all);
        dates = new ArrayList<>(); times = new ArrayList<>();
        for (DateTimeNode node : all) {
            if (node.type == DateTimeNode.TYPE_DATE) dates.add(node);
            if (node.type == DateTimeNode.TYPE_TIME) times.add(node);
        }
        frame.date = best(dates);
        frame.inferredYear = frame.date != null && frame.date.annualRule != null && frame.date.annualRule.explicitYear == 0;
        frame.time = best(times);
        frame.explicitClock = CLOCK.matcher(text).find();
        int timeStart = -1;
        for (DateTimeNode time : times) {
            if (timeStart >= 0 && time.index != timeStart) throw new AlarmParseException(ErrorCode.AMBIGUOUS_TIME);
            timeStart = time.index;
        }
        for (DateTimeNode locator : extractor.periods()) frame.period = locator.text;
        Matcher day = DAY.matcher(text);
        while (day.find()) {
            if (frame.date == null || day.start() < frame.date.index || day.end() > frame.date.index + frame.date.text.length()) {
                frame.day = Integer.parseInt(DateTimeHelper.replaceChineseNumberToArbirc(day.group(1)));
                frame.dayText = day.group(); frame.dayIndex = piece.index + day.start();
            }
        }
        if (repeat.repeatType != TextPattern.REPEAT_NONE) frame.repeat = repeat;
        Matcher request = REQUEST.matcher(text);
        frame.request = request.find();
        frame.subject = frame.request ? text.substring(request.end()) : text;
        // Remove only actual temporal spans from the subject; retain ordinary event words.
        for (DateTimeNode date : dates) frame.subject = frame.subject.replace(date.text, "");
        for (DateTimeNode time : times) {
            frame.subject = frame.subject.replace(time.text, "");
            if (!TextSupport.isEmpty(time.locatorText)) frame.subject = frame.subject.replace(time.locatorText, "");
        }
        if (frame.period != null) frame.subject = frame.subject.replace(frame.period, "");
        if (frame.repeat != null) frame.subject = frame.subject.replace(frame.repeat.patternText, "");
        if (frame.date != null) frame.date.index += piece.index;
        if (frame.time != null) frame.time.index += piece.index;
        return frame;
    }

    private void bindDay(Frame frame, Frame context) {
        if (frame.day < 1 || frame.day > 31) throw new AlarmParseException(ErrorCode.INVALID_DATE);
        if (frame.repeat != null && frame.repeat.repeatType == TextPattern.REPEAT_MONTHLY) return;
        if (context == null || context.date == null) throw new AlarmParseException(ErrorCode.MISSING_DATE_CONTEXT);
        ScheduleTaskBean previous = build(context, ParserTime.now());
        String value = DateTimeResultFilter.getClosestDateTime(previous);
        if (value == null) throw new AlarmParseException(ErrorCode.MISSING_DATE_CONTEXT);
        String date = value.substring(0, 8) + String.format(java.util.Locale.ROOT, "%02d", frame.day);
        DateTimeNode node = fixedDate(date);
        node.text = frame.dayText; node.index = frame.dayIndex;
        frame.date = node;
        frame.inheritedContext = true;
    }

    private ScheduleTaskBean build(Frame frame, Calendar futureReference) {
        String time = frame.time == null ? DateTimeHelper.getCurrentTime() : frame.time.resultText;
        int repeatType = frame.repeat == null ? TextPattern.REPEAT_NONE : frame.repeat.repeatType;
        int interval = frame.repeat == null ? 1 : TextParserFactory.createBasicParser(frame.repeat.patternText).parseFrequent();
        if (interval < 1) throw new AlarmParseException(ErrorCode.INVALID_REPEAT);
        ScheduleTaskBean task = new ScheduleTaskBean();
        task.setSourceText(getSourceText());
        task.setFraquent(interval); task.setRepeatType(repeatType);
        task.setRepeatText(frame.repeat == null ? null : frame.repeat.patternText);
        List<DateTimeNode> nodes = new ArrayList<>();
        DateTimeNode date = copy(frame.date);
        if (date == null) {
            Calendar inferred = repeatType == TextPattern.REPEAT_NONE ? (Calendar) futureReference.clone() : ParserTime.now();
            String[] clock = time.split(":");
            inferred.set(Calendar.HOUR_OF_DAY, Integer.parseInt(clock[0]));
            inferred.set(Calendar.MINUTE, Integer.parseInt(clock[1]));
            inferred.set(Calendar.SECOND, 0); inferred.set(Calendar.MILLISECOND, 0);
            Calendar lower = (Calendar) futureReference.clone(); lower.set(Calendar.SECOND, 0); lower.set(Calendar.MILLISECOND, 0);
            if (repeatType == TextPattern.REPEAT_NONE && inferred.before(lower)) inferred.add(Calendar.DAY_OF_MONTH, 1);
            date = fixedDate(ParserTime.format("yyyy-MM-dd").format(inferred.getTime()));
            date.origin = DateTimeNode.Origin.INFERRED_DATE;
        }
        if (date.annualRule != null && (repeatType == TextPattern.REPEAT_NONE || repeatType == TextPattern.REPEAT_YEARLY)) {
            if (repeatType == TextPattern.REPEAT_YEARLY) date.annualRule.anchorYear = date.annualRule.explicitYear > 0
                    ? date.annualRule.explicitYear : ParserTime.now().get(Calendar.YEAR);
            Calendar resolved = date.annualRule.next(futureReference, time, interval, repeatType == TextPattern.REPEAT_YEARLY);
            date.resultText = ParserTime.format("yyyy-MM-dd").format(resolved.getTime());
            task.setDateTime(date.resultText + " " + time); task.setDateTimeFormat("yyyy-MM-dd HH:mm");
        } else {
            switch (repeatType) {
                case TextPattern.REPEAT_EVERY_DAY:
                case TextPattern.REPEAT_EVERY_WORK_DAY:
                    task.setDateTime(time); task.setDateTimeFormat("HH:mm"); break;
                case TextPattern.REPEAT_WEELY:
                    task.setDateTime(DateTimeHelper.formatWeekTime(date.resultText, time)); task.setDateTimeFormat("E HH:mm"); break;
                case TextPattern.REPEAT_MONTHLY:
                    int day = frame.day > 0 ? frame.day : Integer.parseInt(date.resultText.substring(8));
                    task.setDateTime(DateTimeHelper.formatMonthTime(String.valueOf(day), time)); task.setDateTimeFormat("dd HH:mm"); break;
                case TextPattern.REPEAT_YEARLY:
                    task.setDateTime(date.resultText.substring(5) + " " + time); task.setDateTimeFormat("MM-dd HH:mm"); break;
                default:
                    if (frame.time != null && frame.time.relativeDate != null) {
                        date.resultText = frame.time.relativeDate; date.origin = DateTimeNode.Origin.EXPLICIT;
                    }
                    task.setDateTime(DateTimeHelper.getFullDateTime(date.resultText, time)); task.setDateTimeFormat("yyyy-MM-dd HH:mm");
            }
            if (repeatType != TextPattern.REPEAT_NONE) date.annualRule = null;
        }
        nodes.add(date);
        if (frame.time != null) nodes.add(copy(frame.time));
        else {
            DateTimeNode defaultTime = new DateTimeNode(); defaultTime.type = DateTimeNode.TYPE_TIME;
            defaultTime.text = ""; defaultTime.resultText = time; defaultTime.origin = DateTimeNode.Origin.CURRENT_TIME;
            nodes.add(defaultTime);
        }
        task.setDateTimeNodes(nodes);
        if (repeatType != TextPattern.REPEAT_NONE && task.getAnnualDateRule() == null) {
            task.setCalendarRecurrence(com.smartian.v2.model.CalendarRecurrence.from(task, ParserTime.now()));
        }
        return task;
    }

    private static ReminderRelation lead(String expression) {
        ReminderRelation result = new ReminderRelation();
        Matcher units = UNIT.matcher(expression);
        double minutes = 0;
        while (units.find()) {
            String amount = units.group(1).replace("个", "");
            boolean half = amount.endsWith("半");
            amount = amount.replace("半", "");
            double number = (amount.isEmpty() ? 0 : Integer.parseInt(DateTimeHelper.replaceChineseNumberToArbirc(amount))) + (half ? 0.5 : 0);
            String unit = units.group(2);
            if (unit.equals("天") || unit.equals("日")) {
                if (number != Math.floor(number)) minutes += number * 1440;
                else {
                    if (result.advanceDays + number > 366) throw new AlarmParseException(ErrorCode.UNSUPPORTED_OFFSET);
                    result.advanceDays += (int) number;
                }
            } else if (unit.equals("小时半")) minutes += number * 60 + 30;
            else minutes += number * (unit.equals("小时") ? 60 : unit.startsWith("刻") ? 15 : 1);
        }
        if (minutes != Math.floor(minutes) || minutes + (long) result.advanceDays * 1440 > 366L * 1440)
            throw new AlarmParseException(ErrorCode.UNSUPPORTED_OFFSET);
        result.advanceMinutes = (int) minutes;
        return result;
    }

    private static DateTimeNode best(List<DateTimeNode> nodes) {
        if (nodes.isEmpty()) return null;
        Collections.sort(nodes);
        return nodes.get(nodes.size() - 1);
    }
    private static DateTimeNode fixedDate(String value) {
        try { ParserTime.format("yyyy-MM-dd").parse(value); }
        catch (java.text.ParseException invalid) { throw new AlarmParseException(ErrorCode.INVALID_DATE); }
        DateTimeNode node = new DateTimeNode(); node.text = ""; node.resultText = value;
        return node;
    }
    private static DateTimeNode copy(DateTimeNode source) {
        if (source == null) return null;
        DateTimeNode node = new DateTimeNode();
        node.text = source.text; node.index = source.index; node.type = source.type; node.origin = source.origin;
        node.resultText = source.resultText; node.locatorText = source.locatorText; node.relativeDate = source.relativeDate;
        if (source.annualRule != null) {
            AnnualDateRule from = source.annualRule, rule = new AnnualDateRule();
            rule.kind = from.kind; rule.month = from.month; rule.day = from.day; rule.term = from.term;
            rule.offsetDays = from.offsetDays; rule.explicitYear = from.explicitYear;
            node.annualRule = rule;
        }
        return node;
    }
    private static String cleanSubject(String value) {
        if (value == null) return null;
        value = value.replaceAll("^[，,。；;\\s]*(?:去|要|有|大概)?", "").trim();
        return value.isEmpty() ? null : value;
    }
    private static String spaces(int count) { StringBuilder value = new StringBuilder(); while (count-- > 0) value.append(' '); return value.toString(); }
    private static final class Extractor extends DefaultTextParser {
        Extractor(String source) { super(source, null, -1); }
        void applyPeriod(DateTimeNode period, DateTimeNode time) { handleTimeLocator(period, time); }
        List<DateTimeNode> periods() { List<DateTimeNode> result = parseTimeLocator(getSourceText()); Collections.sort(result); return result; }
    }
    private static final class Piece {
        final String text; final int index; final boolean correcting;
        Piece(String text, int index, boolean correcting) { this.text = text; this.index = index; this.correcting = correcting; }
    }
    private static final class Frame {
        DateTimeNode date, time;
        String period, subject, dayText;
        int day, dayIndex;
        boolean request, correcting, explicitClock, inheritedContext, corrected, inferredYear;
        Frame eventContext;
        TextParserFactory.RepeatInfo repeat;
        ReminderRelation lead;
    }
}
