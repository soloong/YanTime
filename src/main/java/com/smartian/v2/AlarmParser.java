package com.smartian.v2;

import com.smartian.v2.model.ScheduleTaskBean;
import com.smartian.v2.utils.DateTimeResultFilter;
import com.smartian.v2.utils.ParserTime;
import com.smartian.v2.utils.TextSupport;
import java.util.Calendar;

/** Parser entry point without Android UI dependencies. */
public final class AlarmParser {
    private AlarmParser() {}

    public static ScheduleTaskBean parse(String source) { return parse(source, ParserTime.now()); }

    /** Returns null if no future alarm can be inferred. Precision is one minute. */
    public static ScheduleTaskBean parse(String source, Calendar reference) {
        if (TextSupport.isEmpty(source)) return null;
        try (ParserTime.Scope ignored = ParserTime.at(reference)) {
            ScheduleTaskBean task = TextParserFactory.createParser(source).getScheduleTaskBean();
            if (task == null || DateTimeResultFilter.getClosestDateTime(task) == null) return null;
            return task;
        } catch (IllegalArgumentException invalid) { return null; }
    }
}
