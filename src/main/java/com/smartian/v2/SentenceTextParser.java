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
import java.util.BitSet;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Clause-local time frames, followed by explicit reminder/correction relations. */
final class SentenceTextParser extends AbstractTextParser {
    private static final String NUMBER = "[零〇一二两俩仨三四五六七八九十百千万0-9]+";
    private static final Pattern REQUEST = Pattern.compile("提醒(?:我)?|叫我|通知我");
    private static final Pattern NEGATED_REQUEST = Pattern.compile(
            "(?:别|不要|不用|无需|不必|不需要|不再|不)\\s*(?:再\\s*)?(?:提醒|叫我|通知我)"
            + "|取消[^，,。；;！？!?\\n]*?(?:提醒|闹钟)");
    private static final String REPLACEMENT = "(?=\\s*(?:" + NUMBER + "|" + TextPattern.REG_EXP_PAST_REFERENCE.pattern()
            + "|今天|明天|后天|今年|明年|后年|本月|下个?月|下下个?月|周|星期|礼拜|上午|下午|晚上|凌晨|中午|早上|" + solarTerms() + "|春节|元旦|中秋节|端午节|国庆节|劳动节))";
    private static final String SPOKEN_CHANGE = "啊\\s*[,，]?\\s*不(?:对)?(?:(?=\\s*(?:[，,。；;！？!?\\n]|$))|" + REPLACEMENT + ")";
    private static final String CHANGE = SPOKEN_CHANGE + "|不对|(?:改成|改为|换成|而是)" + REPLACEMENT;
    private static final String ALTERNATIVE = "或(?:者|是)?";
    private static final Pattern CORRECTION = Pattern.compile(CHANGE);
    private static final Pattern POSSIBLE_ALTERNATIVE = Pattern.compile(ALTERNATIVE + REPLACEMENT);
    private static final Pattern ADVANCE_INTENT = Pattern.compile("提前\\s*(?:负|-|半|" + NUMBER + ")");
    private static final Pattern SEPARATOR = Pattern.compile("[，,。；;！？!?\\n]+|(" + CHANGE + ")|(" + ALTERNATIVE
            + ")|(?=提前\\s*(?:负|-|半|" + NUMBER + "))");
    private static final Pattern CLOCK = Pattern.compile(NUMBER + "点|[0-9]{1,2}:[0-9]{1,2}");
    private static final Pattern NUMBERED_TIME = Pattern.compile(CLOCK.pattern()
            + "|" + NUMBER + "\\s*(?:[年月日号/-]|个?(?:小时|分钟|秒|天|周|星期|礼拜|刻钟)半?(?:之|以)?后)");
    private static final Pattern LEADING_NUMBER = Pattern.compile(NUMBER);
    private static final Pattern PUNCTUATION = Pattern.compile("[，,。；;！？!?\\n]");
    private static final Pattern TRAILING_DURATION = Pattern.compile("^\\s*(?:半|" + NUMBER + "(?:秒|分|时|小时|分钟|天|日|刻))");
    private static final Pattern PERIOD = Pattern.compile("凌晨|早上|上午|中午|下午(?!茶)|晚上|傍晚|明晚|明早|今晚");
    private static final String AMOUNT = "(?:" + NUMBER + "个?半|" + NUMBER + "|半)个?";
    private static final String DURATION_UNIT = "小时半|小时|分钟|分|天|日|刻钟|刻";
    private static final Pattern LEAD = Pattern.compile("提前\\s*((?:" + AMOUNT + "(?:" + DURATION_UNIT + ")\\s*)+)");
    private static final Pattern UNIT = Pattern.compile("(" + AMOUNT + ")(" + DURATION_UNIT + ")");
    private static final Pattern DAY = Pattern.compile("(" + NUMBER + ")(日|号)");
    private static final Pattern REMINDER_DAY = Pattern.compile(
            "今天|今日|明天|明日|后天|后日|今早|今晚|明早|明晚");
    private static final Pattern TOPIC_CLOCK = Pattern.compile("(?:(?:" + REMINDER_DAY.pattern() + ")\\s*)?"
            + "(?:(?:" + PERIOD.pattern() + ")\\s*)?(?:" + CLOCK.pattern() + ")(?:半)?\\s*"
            + "(?:会议|例会|活动|课程|航班)?的");
    private static final Pattern REMINDER_CLOCK = Pattern.compile(
            "现在|此刻|马上|立即|凌晨|早上|上午|中午|下午|晚上|傍晚|"
            + NUMBER + "|半(?:个?小时|分钟)[之以]?后|下(?:下)?(?:个|一个|一)?(?:月|周|星期|礼拜)|本月|本周|这周|周|星期|礼拜|"
            + "今年|明年|后年|春节|元旦|中秋节|端午节|国庆节|劳动节|圣诞节|耶诞节|平安夜|" + solarTerms());
    private ScheduleTaskBean result;
    private boolean parsed;

    SentenceTextParser(String source) { super(source, null, -1); }

    static boolean needsComposition(String source) {
        if (source == null) return false;
        Matcher request = REQUEST.matcher(source);
        return CORRECTION.matcher(source).find() || ADVANCE_INTENT.matcher(source).find()
                || TextPattern.REG_EXP_PAST_REFERENCE.matcher(source).find()
                || NEGATED_REQUEST.matcher(source).find()
                || (request.find() && (PUNCTUATION.matcher(source).find()
                || multiple(CLOCK, source) || multiple(PERIOD, source) || multiple(DAY, source)
                || POSSIBLE_ALTERNATIVE.matcher(source).find()
                || subjectOnlyAfterRequest(source, request.end())));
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
        AlarmParseException negation = null;
        boolean correcting = false;
        int start = 0;
        Matcher separators = SEPARATOR.matcher(source);
        List<Piece> pieces = new ArrayList<>();
        while (separators.find()) {
            if (separators.start() == separators.end() && advanceInSubject(source, start, separators.start())) continue;
            if (separators.group(1) != null && editsTaskText(source.substring(start, separators.start()), separators.group(1))) continue;
            boolean alternative = separators.group(2) != null;
            if (alternative && !isTimeAlternative(source, start, separators.start(), separators.end())) continue;
            if (separators.start() > start) pieces.add(new Piece(source.substring(start, separators.start()), start, correcting));
            if (separators.group(1) != null || alternative) correcting = true;
            else if (separators.start() > start) correcting = false;
            start = separators.end();
        }
        if (start < source.length()) pieces.add(new Piece(source.substring(start), start, correcting));
        else if (correcting) throw new AlarmParseException(ErrorCode.MISSING_CORRECTION);
        for (Piece piece : splitInline(pieces)) {
            AlarmParseException ignoredRequest = noReminder(piece);
            if (ignoredRequest != null) {
                negation = ignoredRequest;
                continue;
            }
            Frame described = target != null ? target : context;
            if (described != null && isSubjectContinuation(piece)) {
                appendSubject(described, source, piece);
                continue;
            }
            if (piece.text.equals(source) && !ADVANCE_INTENT.matcher(source).find()) {
                Matcher request = REQUEST.matcher(source);
                if (request.find() && subjectOnlyAfterRequest(source, request.end())) {
                    String prefix = source.substring(0, request.end());
                    if (TextParserFactory.getRepeatInfo(prefix).repeatType != TextPattern.REPEAT_NONE) {
                        ScheduleTaskBean recurring = TextParserFactory.createBasicParser(prefix).getScheduleTaskBean();
                        if (recurring != null) {
                            recurring.setSourceText(source);
                            recurring.setSubjectText(cleanSubject(source.substring(request.end())));
                        }
                        return recurring;
                    }
                }
            }
            Frame frame;
            try { frame = extract(piece); }
            catch (AlarmParseException failure) { throw rebase(failure, piece.index); }
            boolean ownDate = frame.date != null || frame.day != 0;
            boolean ownTime = frame.time != null;
            boolean ownSubject = frame.subject != null;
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
                if (frame.request && !frame.correcting && previous.explicitClock
                        && !(previous == target && previous.correcting && !ownDate && !ownTime)) {
                    frame.eventContext = previous;
                }
                if (frame.date == null) { frame.date = copy(previous.date); frame.inferredYear = previous.inferredYear; }
                if (frame.time == null) frame.time = copy(previous.time);
                if (frame.period == null) frame.period = previous.period;
                if (frame.repeat == null) frame.repeat = previous.repeat;
                if (frame.subject == null) frame.subject = previous.subject;
            }
            if (frame.day != 0) bindDay(frame, previous);
            if (ownTime && frame.time.relativeDate == null && frame.period != null
                    && TextSupport.isEmpty(frame.time.locatorText)) {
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
                boolean completesCorrection = frame.request && !ownDate && !ownTime
                        && target != null && previous == target && target.correcting && !target.request;
                if (target != null && !frame.correcting
                        && !completesCorrection
                        && !(frame.lead != null && !ownDate && !ownTime && previous == target))
                    throw new AlarmParseException(ErrorCode.MULTIPLE_REMINDERS);
                if (frame.date == null && frame.time == null) throw new AlarmParseException(ErrorCode.NO_TIME);
                target = frame;
            }
            if (temporal && !frame.request && !frame.correcting && frame.lead == null && target != null) {
                if (target.subject == null) {
                    target.subject = frame.subject;
                    if (frame.explicitClock) target.eventContext = frame;
                } else if (ownSubject) {
                    appendSubject(target, source, piece);
                }
            }
            if (temporal) context = frame;
        }
        if (target == null && negation != null) throw negation;
        if (target == null) target = context;
        if (target == null) return null;
        if (isPastReference(target.date)
                && (target.time == null || target.time.relativeDate == null
                || target.time.index < target.date.index + target.date.text.length())) {
            throw new AlarmParseException(ErrorCode.PAST_TIME, target.date.index,
                    target.date.index + target.date.text.length());
        }
        Calendar reference = ParserTime.now();
        ScheduleTaskBean task;
        if (target.lead == null) {
            task = build(target, reference);
            if (target.eventContext != null) {
                try {
                    task.setEventDateTime(DateTimeResultFilter.getClosestDateTime(build(target.eventContext, reference), reference));
                } catch (AlarmParseException invalidEvent) {
                    if (invalidEvent.code != ErrorCode.PAST_TIME) throw invalidEvent;
                }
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
        task.setSubjectText(target.subject == null ? "" : target.subject);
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

    private static boolean advanceInSubject(String source, int clauseStart, int advanceStart) {
        if (!REQUEST.matcher(source.substring(clauseStart, advanceStart)).find()) return false;
        Matcher lead = LEAD.matcher(source);
        if (!lead.find(advanceStart) || lead.start() != advanceStart) return false;
        Matcher punctuation = PUNCTUATION.matcher(source);
        int end = punctuation.find(lead.end()) ? punctuation.start() : source.length();
        String rest = source.substring(lead.end(), end).trim();
        return !rest.isEmpty() && !REQUEST.matcher(rest).find();
    }

    private static boolean isSubjectContinuation(Piece piece) {
        String text = piece.text.trim();
        return !piece.correcting && !REQUEST.matcher(text).find() && !ADVANCE_INTENT.matcher(text).lookingAt()
                && !startsWithReminderTime(text) && !TextPattern.REG_EXP_PAST_REFERENCE.matcher(text).lookingAt();
    }

    private static void appendSubject(Frame frame, String source, Piece piece) {
        String continuation = cleanSubject(piece.text);
        if (continuation == null) return;
        char separator = piece.index > 0 ? source.charAt(piece.index - 1) : '，';
        if (!PUNCTUATION.matcher(String.valueOf(separator)).matches()) separator = '，';
        frame.subject = frame.subject == null ? continuation
                : frame.subject + separator + continuation;
    }

    private static boolean editsTaskText(String before, String marker) {
        if (!marker.equals("改成") && !marker.equals("改为") && !marker.equals("换成")) return false;
        Matcher request = REQUEST.matcher(before);
        if (!request.find()) return false;
        String task = before.substring(request.end()).trim();
        return task.startsWith("把") || task.startsWith("将");
    }

    private static boolean isTimeAlternative(String source, int clauseStart, int conjunctionStart, int conjunctionEnd) {
        Matcher punctuation = PUNCTUATION.matcher(source);
        int clauseEnd = punctuation.find(conjunctionEnd) ? punctuation.start() : source.length();
        String after = source.substring(conjunctionEnd, clauseEnd).trim();
        if (!startsWithReminderTime(after) && !TextPattern.REG_EXP_PAST_REFERENCE.matcher(after).lookingAt()) return false;
        if (LEADING_NUMBER.matcher(after).lookingAt() && !NUMBERED_TIME.matcher(after).lookingAt()) return false;
        String before = source.substring(clauseStart, conjunctionStart);
        Matcher earlierRequest = REQUEST.matcher(before);
        // An alternative in the task description needs its own reminder verb to change the schedule.
        return !earlierRequest.find() || before.substring(earlierRequest.end()).trim().isEmpty()
                || REQUEST.matcher(after).find();
    }

    /** ASR often omits punctuation: split at the second temporal frame near the reminder verb. */
    private List<Piece> splitInline(List<Piece> pieces) {
        List<Piece> result = new ArrayList<>();
        for (Piece piece : pieces) {
            try {
                Matcher request = REQUEST.matcher(piece.text);
                if (!request.find() || ADVANCE_INTENT.matcher(piece.text).find() || noReminder(piece) != null) {
                    result.add(piece); continue;
                }
                String timing = subjectOnlyAfterRequest(piece.text, request.end())
                        ? piece.text.substring(0, request.end()) : piece.text;
                Extractor extractor = new Extractor(timing);
                List<DateTimeNode> times = distinct(extractor.getParseTime());
                List<DateTimeNode> dates = extractor.getParseDate();
                FestivalFilter.mergeDateNodes(dates, FestivalFilter.getInstance().getFilterDateNodes(timing));
                dates = distinct(dates);
                int boundary = -1, previousEnd = -1;
                if (times.size() > 1) {
                    DateTimeNode last = times.get(times.size() - 1), previous = times.get(times.size() - 2);
                    boundary = last.index; previousEnd = previous.index + previous.text.length();
                    for (DateTimeNode date : dates) if (date.index >= previousEnd && date.index < boundary) boundary = date.index;
                    Matcher day = DAY.matcher(timing);
                    while (day.find()) if (day.start() >= previousEnd && day.start() < boundary) boundary = day.start();
                    Matcher period = PERIOD.matcher(timing);
                    while (period.find()) if (period.start() >= previousEnd && period.start() < boundary) boundary = period.start();
                } else if (dates.size() > 1) {
                    boundary = dates.get(dates.size() - 1).index;
                } else {
                    Matcher periods = PERIOD.matcher(timing);
                    int count = 0;
                    while (periods.find()) { count++; if (count > 1) boundary = periods.start(); }
                    if (dates.size() == 1) {
                        Matcher days = DAY.matcher(timing);
                        int end = dates.get(0).index + dates.get(0).text.length();
                        while (days.find()) if (days.start() >= end && (boundary < 0 || days.start() < boundary)) boundary = days.start();
                    }
                }
                if (boundary >= request.end()) {
                    for (DateTimeNode date : dates) {
                        if (date.index < request.start() && isPastDate(date)
                                && startsWithReminderTime(piece.text.substring(request.end()))) {
                            // With a past event before the verb, the date after it belongs to the request.
                            boundary = request.start();
                            break;
                        }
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

    private static AlarmParseException noReminder(Piece piece) {
        Matcher negation = NEGATED_REQUEST.matcher(piece.text);
        if (!negation.find()) return null;
        Matcher request = REQUEST.matcher(piece.text);
        if (request.find() && negation.start() > request.start()) return null;
        return new AlarmParseException(ErrorCode.REMINDER_NOT_REQUESTED,
                piece.index + negation.start(), piece.index + negation.end());
    }

    private static boolean subjectOnlyAfterRequest(String text, int requestEnd) {
        String suffix = text.substring(requestEnd);
        return !suffix.trim().isEmpty() && !startsWithReminderTime(suffix) && !REQUEST.matcher(suffix).find();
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
        Matcher originalRequest = REQUEST.matcher(text);
        boolean subjectOnly = originalRequest.find() && subjectOnlyAfterRequest(text, originalRequest.end());
        String explicitSubject = subjectOnly ? text.substring(originalRequest.end()) : null;
        if (subjectOnly) text = text.substring(0, originalRequest.end());
        Matcher lead = LEAD.matcher(text);
        if (lead.find()) {
            frame.lead = lead(lead.group(1));
            if (TRAILING_DURATION.matcher(text.substring(lead.end())).find())
                throw new AlarmParseException(ErrorCode.UNSUPPORTED_OFFSET);
            text = text.substring(0, lead.start()) + spaces(lead.end() - lead.start()) + text.substring(lead.end());
            if (LEAD.matcher(text).find()) throw new AlarmParseException(ErrorCode.AMBIGUOUS_TIME);
        }
        if (ADVANCE_INTENT.matcher(text).find()) throw new AlarmParseException(ErrorCode.UNSUPPORTED_OFFSET);
        Matcher request = REQUEST.matcher(text);
        frame.request = request.find();
        String timeText = text;
        Extractor extractor = new Extractor(timeText);
        List<DateTimeNode> dates = extractor.getParseDate();
        FestivalFilter.mergeDateNodes(dates, FestivalFilter.getInstance().getFilterDateNodes(timeText));
        List<DateTimeNode> times = extractor.getParseTime();
        TextParserFactory.RepeatInfo repeat = TextParserFactory.getRepeatInfo(timeText);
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
        frame.explicitClock = CLOCK.matcher(timeText).find();
        int timeStart = -1;
        for (DateTimeNode time : times) {
            if (timeStart >= 0 && time.index != timeStart) throw new AlarmParseException(ErrorCode.AMBIGUOUS_TIME);
            timeStart = time.index;
        }
        for (DateTimeNode locator : extractor.periods()) frame.period = locator.text;
        Matcher day = DAY.matcher(timeText);
        while (day.find()) {
            if (frame.date == null || day.start() < frame.date.index || day.end() > frame.date.index + frame.date.text.length()) {
                frame.day = Integer.parseInt(DateTimeHelper.replaceChineseNumberToArbirc(day.group(1)));
                frame.dayText = day.group(); frame.dayIndex = piece.index + day.start();
            }
        }
        if (repeat.repeatType != TextPattern.REPEAT_NONE) frame.repeat = repeat;
        int subjectStart = frame.request ? request.end() : 0;
        frame.subject = cleanSubject(subjectOnly ? explicitSubject
                : subjectFromSpans(text, subjectStart, dates, times, frame, piece.index));
        if (frame.request && "的".equals(frame.subject)) frame.subject = null;
        if (frame.date != null) frame.date.index += piece.index;
        if (frame.time != null) frame.time.index += piece.index;
        return frame;
    }

    private static String subjectFromSpans(String text, int start, List<DateTimeNode> dates,
                                          List<DateTimeNode> times, Frame frame, int pieceIndex) {
        BitSet consumed = new BitSet(text.length());
        for (DateTimeNode date : dates) TextSupport.markSpan(consumed, text, date.index, date.text);
        for (DateTimeNode time : times) {
            TextSupport.markSpan(consumed, text, time.index, time.text);
            if (!TextSupport.isEmpty(time.locatorText)) {
                int locator = text.lastIndexOf(time.locatorText, time.index);
                TextSupport.markSpan(consumed, text, locator, time.locatorText);
            }
        }
        if (frame.dayText != null) TextSupport.markSpan(consumed, text, frame.dayIndex - pieceIndex, frame.dayText);
        if (frame.repeat != null) TextSupport.markSpan(consumed, text, frame.repeat.index, frame.repeat.patternText);
        return TextSupport.remainingText(text, consumed, start);
    }

    private static boolean isPastReference(DateTimeNode date) {
        return date != null && date.text != null && TextPattern.REG_EXP_PAST_REFERENCE.matcher(date.text).matches();
    }

    private static boolean isPastDate(DateTimeNode date) {
        return isPastReference(date) || (date != null && date.annualRule != null
                && (date.annualRule.explicitYear > 0 || date.annualRule.anchorYear > 0)
                && date.resultText.compareTo(DateTimeHelper.getToday()) < 0);
    }

    /** A date embedded in the reminder's topic cannot reschedule a past event. */
    private static boolean startsWithReminderTime(String subject) {
        String suffix = subject.trim();
        if (suffix.isEmpty()) return false;
        if (suffix.startsWith("在") || suffix.startsWith("到") || suffix.startsWith("于")) {
            suffix = suffix.substring(1).trim();
        }
        Matcher day = REMINDER_DAY.matcher(suffix);
        if (day.lookingAt()) return !suffix.substring(day.end()).trim().startsWith("的");
        if (suffix.startsWith("下午茶") || TOPIC_CLOCK.matcher(suffix).lookingAt()) return false;
        if (LEADING_NUMBER.matcher(suffix).lookingAt()) return NUMBERED_TIME.matcher(suffix).lookingAt();
        return REMINDER_CLOCK.matcher(suffix).lookingAt();
    }

    private void bindDay(Frame frame, Frame context) {
        if (frame.day < 1 || frame.day > 31) throw new AlarmParseException(ErrorCode.INVALID_DATE);
        if (frame.repeat != null && frame.repeat.repeatType == TextPattern.REPEAT_MONTHLY) return;
        if (context != null && isPastReference(context.date)) return;
        if (context == null || context.date == null) throw new AlarmParseException(ErrorCode.MISSING_DATE_CONTEXT);
        String value = context.date.resultText;
        AnnualDateRule rule = context.date.annualRule;
        if (rule != null && rule.explicitYear == 0 && rule.anchorYear == 0) {
            value = DateTimeResultFilter.getClosestDateTime(build(context, ParserTime.now()));
            if (value == null) throw new AlarmParseException(ErrorCode.MISSING_DATE_CONTEXT);
        }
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
        if (repeatType == TextPattern.REPEAT_NONE && frame.time != null && frame.time.relativeDate != null
                && (frame.date == null || frame.time.index >= date.index + date.text.length())) {
            date.annualRule = null;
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
            rule.anchorYear = from.anchorYear;
            node.annualRule = rule;
        }
        return node;
    }
    private static String cleanSubject(String value) {
        if (value == null) return null;
        value = value.replaceAll("^[，,。；;\\s]+", "").trim();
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
