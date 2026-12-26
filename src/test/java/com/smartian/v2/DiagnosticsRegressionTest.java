package com.smartian.v2;

import com.smartian.v2.AlarmParseResult.ErrorCode;
import com.smartian.v2.AlarmParseResult.Assumption;
import com.smartian.v2.utils.ParserTime;
import java.util.*;
import static com.smartian.v2.ParserRegressionTest.*;

public final class DiagnosticsRegressionTest {
    private static final String NOW = "2026-12-03 10:30";
    private static void failure(ErrorCode code, String source) throws Exception {
        AlarmParseResult result = AlarmParser.parseDetailed(source, at(NOW));
        equal(code, result.getErrorCode());
        equal(false, result.isSuccess()); equal(null, result.getTask()); equal(null, result.getNextTriggerTime());
        equal(Collections.emptyList(), result.getAssumptions());
        equal(null, AlarmParser.parse(source, at(NOW)));
    }
    private static void facts(String source, Assumption... expected) throws Exception {
        AlarmParseResult result = AlarmParser.parseDetailed(source, at(NOW));
        equal(ErrorCode.NONE, result.getErrorCode());
        equal(new HashSet<>(Arrays.asList(expected)), new HashSet<>(result.getAssumptions()));
    }
    public static void run() throws Exception {
        failure(ErrorCode.EMPTY_INPUT, null); failure(ErrorCode.EMPTY_INPUT, "  ");
        equal(ErrorCode.INVALID_REFERENCE, AlarmParser.parseDetailed("明天九点", null).getErrorCode());
        failure(ErrorCode.NO_TIME, "提醒我喝水");
        failure(ErrorCode.INVALID_DATE, "2027年2月29日上午九点提醒我");
        failure(ErrorCode.INVALID_DATE, "4月31日上午九点提醒我");
        failure(ErrorCode.INVALID_DATE, "下个月32日上午九点提醒我");
        failure(ErrorCode.INVALID_DATE, "每月32号上午九点提醒我");
        failure(ErrorCode.INVALID_TIME, "明天25点提醒我");
        failure(ErrorCode.INVALID_TIME, "每周一25点提醒我");
        failure(ErrorCode.INVALID_TIME, "每月31号25点提醒我");
        failure(ErrorCode.INVALID_TIME, "每年25点提醒我");
        failure(ErrorCode.PAST_TIME, "今年清明上午九点提醒我");
        failure(ErrorCode.PAST_TIME, "今天上午九点提醒我");
        for (String past : new String[] {"昨天", "昨日", "昨晚", "前天", "前日", "大前天"}) {
            failure(ErrorCode.PAST_TIME, past + "开会，提前半小时提醒我");
            failure(ErrorCode.PAST_TIME, past + "下午三点开会，提前半小时提醒我");
            failure(ErrorCode.PAST_TIME, past + "下午三点提醒我开会");
        }
        failure(ErrorCode.CALENDAR_OUT_OF_RANGE, "2101年清明上午九点提醒我");
        failure(ErrorCode.INVALID_REPEAT, "每0天上午九点提醒我");
        failure(ErrorCode.NO_FUTURE_OCCURRENCE, "每四年2月29日上午九点提醒我");
        failure(ErrorCode.MULTIPLE_REMINDERS, "明天九点提醒我开会，后天十点提醒我跑步");
        failure(ErrorCode.AMBIGUOUS_TIME, "明天下午三点开会，提前一天上午九点提醒我");
        failure(ErrorCode.MISSING_EVENT, "提前半小时提醒我");
        failure(ErrorCode.MISSING_CORRECTION, "明天九点，不对");
        failure(ErrorCode.MISSING_DATE_CONTEXT, "24日下午五点提醒我，不对，改成六点");
        failure(ErrorCode.UNSUPPORTED_OFFSET, "明天下午三点开会，提前负三分钟提醒我");
        failure(ErrorCode.UNSUPPORTED_OFFSET, "明天下午三点开会，提前半分钟提醒我");

        facts("明天上午九点提醒我");
        facts("明天提醒我", Assumption.CURRENT_TIME);
        facts("清明提醒我", Assumption.CURRENT_TIME, Assumption.INFERRED_YEAR);
        facts("清明上午九点提醒我", Assumption.INFERRED_YEAR);
        facts("2027年清明上午九点提醒我");
        facts("明天下午提醒我", Assumption.PERIOD_DEFAULT);
        facts("九点提醒我", Assumption.INFERRED_DATE);
        facts("两小时后提醒我");
        facts("每隔两天上午九点提醒我", Assumption.RECURRENCE_ANCHORED);
        facts("每晚提醒我", Assumption.PERIOD_DEFAULT, Assumption.RECURRENCE_ANCHORED);
        facts("明天九点，不对，改成十点提醒我", Assumption.CONTEXT_INHERITED, Assumption.TIME_CORRECTED);
        facts("明天下午三点开会，提前半小时提醒我", Assumption.CONTEXT_INHERITED, Assumption.ADVANCE_REMINDER);
        // Defaults used only while exploring a discarded event must not appear on the selected reminder.
        AlarmParseResult partial = AlarmParser.parseDetailed("3月25日有会，24日下午五点提醒我准备", at("2026-03-01 10:30"));
        equal(new HashSet<>(Arrays.asList(Assumption.CONTEXT_INHERITED, Assumption.INFERRED_YEAR)), new HashSet<>(partial.getAssumptions()));

        String invalid = "请在2027年2月29日上午九点提醒我";
        AlarmParseResult span = AlarmParser.parseDetailed(invalid, at(NOW));
        equal("2027年2月29日", invalid.substring(span.getErrorStart(), span.getErrorEnd()));
        String laterClause = "🎤明天九点开会，2027年2月29日上午九点提醒我";
        AlarmParseResult laterSpan = AlarmParser.parseDetailed(laterClause, at(NOW));
        equal(ErrorCode.INVALID_DATE, laterSpan.getErrorCode());
        equal("2027年2月29日", laterClause.substring(laterSpan.getErrorStart(), laterSpan.getErrorEnd()));
        AlarmParseResult success = AlarmParser.parseDetailed("明天下午三点开会，提前半小时提醒我", at(NOW));
        equal("2026-12-04 14:30", success.getNextTriggerTime());
        equal("2026-12-04 15:00", success.getEventTime());
        equal("Asia/Shanghai", success.getTimeZoneId());
        equal(Long.valueOf(at(NOW).getTimeInMillis()), success.getReferenceEpochMillis());
        boolean immutable = false;
        try { success.getAssumptions().clear(); } catch (UnsupportedOperationException expected) { immutable = true; }
        equal(true, immutable);

        equal("2029-06-01 09:00", AlarmParser.parseDetailed("每三年6月1日上午九点提醒我", at("2026-07-01 10:30")).getNextTriggerTime());
        AlarmParseResult longInterval = AlarmParser.parseDetailed("每12年清明上午九点提醒我", at(NOW));
        equal(0, longInterval.getTask().getAnnualDateRule().explicitYear);
        equal(2026, longInterval.getTask().getAnnualDateRule().anchorYear);
        java.io.ByteArrayOutputStream serialized = new java.io.ByteArrayOutputStream();
        new java.io.ObjectOutputStream(serialized).writeObject(success);
        AlarmParseResult restored = (AlarmParseResult) new java.io.ObjectInputStream(new java.io.ByteArrayInputStream(serialized.toByteArray())).readObject();
        equal(success.getNextTriggerTime(), restored.getNextTriggerTime());
        equal(success.getAssumptions(), restored.getAssumptions());
        try (com.smartian.v2.utils.ParseDiagnostics.Scope outer = com.smartian.v2.utils.ParseDiagnostics.begin()) {
            com.smartian.v2.utils.ParseDiagnostics.reject(ErrorCode.INVALID_REPEAT);
            equal(ErrorCode.PAST_TIME, AlarmParser.parseDetailed("今年清明", at(NOW)).getErrorCode());
            equal(ErrorCode.INVALID_REPEAT, outer.getFailure().code);
        }
        final java.util.concurrent.atomic.AtomicInteger invocations = new java.util.concurrent.atomic.AtomicInteger();
        com.smartian.v2.filters.TextParserInterceptorManager manager = com.smartian.v2.filters.TextParserInterceptorManager.getInstance();
        final int interceptorId = 710322;
        manager.register(interceptorId, new com.smartian.v2.filters.IDateTimeNodeInterceptor() {
            public boolean isSupportedRepeatType(int repeatType) { return true; }
            public java.util.List<com.smartian.v2.model.DateTimeNode> handleOnIntercept(AbstractTextParser parser, int repeatType,
                    java.util.List<com.smartian.v2.model.DateTimeNode> nodes) {
                invocations.incrementAndGet();
                if (parser.getSourceText().contains("错误日期")) {
                    com.smartian.v2.model.DateTimeNode node = new com.smartian.v2.model.DateTimeNode();
                    node.index = 0; node.text = "错误日期"; node.resultText = "2026-02-30"; nodes.add(node);
                }
                return nodes;
            }
        });
        try {
            equal(ErrorCode.NONE, AlarmParser.parseDetailed("明天九点", at(NOW)).getErrorCode()); equal(1, invocations.get());
            equal(ErrorCode.INVALID_DATE, AlarmParser.parseDetailed("错误日期九点提醒我", at(NOW)).getErrorCode());
        }
        finally { manager.unregister(interceptorId); }

        try (ParserTime.Scope ignored = ParserTime.at(at(NOW))) {
            AlarmParser.parseDetailed("今年清明", at("2028-12-01 10:30"));
            equal(at(NOW).getTimeInMillis(), ParserTime.millis());
        }
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(4);
        try {
            List<java.util.concurrent.Future<ErrorCode>> pending = new ArrayList<>();
            for (int i = 0; i < 40; i++) {
                final boolean valid = i % 2 == 0;
                pending.add(pool.submit(() -> AlarmParser.parseDetailed(valid ? "明天九点" : "今年清明", at(NOW)).getErrorCode()));
            }
            for (int i = 0; i < pending.size(); i++) equal(i % 2 == 0 ? ErrorCode.NONE : ErrorCode.PAST_TIME, pending.get(i).get());
        } finally { pool.shutdown(); }
    }
}
