package com.smartian.v2;

import com.smartian.v2.model.DateTimeNode;
import com.smartian.v2.model.ScheduleTaskBean;
import com.smartian.v2.utils.*;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.EnumSet;
import java.util.Collections;
import com.smartian.v2.AlarmParseResult.ErrorCode;
import com.smartian.v2.AlarmParseResult.Assumption;

/** Parser entry point without Android UI dependencies. */
public final class AlarmParser {
    private AlarmParser() {}
    public static ScheduleTaskBean parse(String source) { return parse(source, ParserTime.now()); }
    /** Legacy nullable API; detailed outcomes are available from parseDetailed. */
    public static ScheduleTaskBean parse(String source, Calendar reference) {
        return parseDetailed(source, reference).getTask();
    }
    public static AlarmParseResult parseDetailed(String source) { return parseDetailed(source, ParserTime.now()); }
    public static AlarmParseResult parseDetailed(String source, Calendar reference) {
        if (reference == null) return failed(ErrorCode.INVALID_REFERENCE, null, null);
        Calendar captured = (Calendar) reference.clone();
        if (source == null || source.trim().isEmpty()) return failed(ErrorCode.EMPTY_INPUT, captured, null);
        try (ParserTime.Scope clock = ParserTime.at(captured); ParseDiagnostics.Scope diagnostics = ParseDiagnostics.begin()) {
            try {
                AbstractTextParser parser = TextParserFactory.createParser(source);
                ScheduleTaskBean task = parser.getScheduleTaskBean();
                String next = task == null ? null : DateTimeResultFilter.getClosestDateTime(task);
                if (next == null) {
                    AlarmParseException failure = diagnostics.getFailure();
                    return failed(failure == null ? ErrorCode.UNSUPPORTED_EXPRESSION : failure.code, captured, failure);
                }
                if (!(parser instanceof SentenceTextParser) && task.getSubjectText() == null) {
                    task.setSubjectText(DateTimeResultFilter.extractSubject(source, task));
                }
                EnumSet<Assumption> facts = EnumSet.noneOf(Assumption.class);
                assumptions(task, facts);
                return new AlarmParseResult(ErrorCode.NONE, task, next, captured, new ArrayList<>(facts), -1, -1);
            } catch (IllegalArgumentException failure) {
                AlarmParseException typed = failure instanceof AlarmParseException ? (AlarmParseException) failure : diagnostics.getFailure();
                return failed(typed == null ? ErrorCode.UNSUPPORTED_EXPRESSION : typed.code, captured, typed);
            }
        }
    }
    private static AlarmParseResult failed(ErrorCode code, Calendar reference, AlarmParseException failure) {
        return new AlarmParseResult(code, null, null, reference, Collections.<Assumption>emptyList(),
                failure == null ? -1 : failure.start, failure == null ? -1 : failure.end);
    }
    private static void assumptions(ScheduleTaskBean task, EnumSet<Assumption> facts) {
        facts.addAll(task.getAssumptionCodes());
        if (task.getReminderRelation() != null) {
            facts.add(Assumption.ADVANCE_REMINDER);
            assumptions(task.getReminderRelation().event, facts);
        }
        if (task.getCalendarRecurrence() != null) facts.add(Assumption.RECURRENCE_ANCHORED);
        if (task.getDateTimeNodes() == null) return;
        for (DateTimeNode node : task.getDateTimeNodes()) {
            if (node.origin == DateTimeNode.Origin.CURRENT_TIME) facts.add(Assumption.CURRENT_TIME);
            if (node.origin == DateTimeNode.Origin.PERIOD_DEFAULT) facts.add(Assumption.PERIOD_DEFAULT);
            if (node.origin == DateTimeNode.Origin.INFERRED_DATE) facts.add(Assumption.INFERRED_DATE);
            if (node.annualRule != null && node.annualRule.explicitYear == 0) facts.add(Assumption.INFERRED_YEAR);
        }
    }
}
