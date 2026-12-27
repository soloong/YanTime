package com.smartian.v2;

import com.smartian.v2.model.ScheduleTaskBean;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/** Detailed outcome of one parse; explanations are facts, not confidence scores. */
public final class AlarmParseResult implements Serializable {
    private static final long serialVersionUID = 1L;
    public enum ErrorCode {
        NONE("解析成功"), EMPTY_INPUT("输入为空"), INVALID_REFERENCE("缺少基准时间"),
        INVALID_NUMBER("数字格式无效或超出支持范围"), AMBIGUOUS_NUMBER("数字含义不明确，请使用完整表达"),
        NO_TIME("未识别到可用的日期或时刻"), INVALID_DATE("日期不存在或格式无效"),
        INVALID_TIME("时刻无效"), PAST_TIME("指定的提醒时间已经过去"),
        CALENDAR_OUT_OF_RANGE("日期超出历法数据支持范围"), INVALID_REPEAT("重复间隔无效"),
        NO_FUTURE_OCCURRENCE("重复规则中找不到有效的未来时间"),
        MULTIPLE_REMINDERS("一句话中存在多个独立提醒，当前接口只能返回一个闹钟"),
        AMBIGUOUS_TIME("时间之间的关系不明确"), MISSING_EVENT("提前提醒缺少事件时间"),
        MISSING_DATE_CONTEXT("省略的日期缺少可继承的月份"),
        MISSING_CORRECTION("纠正表达缺少替换时间"),
        UNSUPPORTED_OFFSET("提前量不受支持或超出分钟精度及366天范围"),
        UNSUPPORTED_EXPRESSION("暂不支持该时间表达"),
        REMINDER_NOT_REQUESTED("句子明确要求不创建提醒");
        private final String message;
        ErrorCode(String message) { this.message = message; }
        public String getMessage() { return message; }
    }
    public enum Assumption {
        INFERRED_YEAR("未指定年份，已按未来时间推定"),
        INFERRED_DATE("未指定日期，已按未来时刻推定"),
        CURRENT_TIME("未指定时刻，沿用基准时间的时分"),
        PERIOD_DEFAULT("只指定了时段，使用该时段的默认时刻策略"),
        CONTEXT_INHERITED("从前文继承了时间信息"),
        TIME_CORRECTED("采用纠正后的时间"),
        ADVANCE_REMINDER("从事件时间减去提前量"),
        RECURRENCE_ANCHORED("重复周期使用解析时确定的起算基准");
        private final String description;
        Assumption(String description) { this.description = description; }
        public String getDescription() { return description; }
    }

    private final ErrorCode errorCode;
    private final ScheduleTaskBean task;
    private final String nextTriggerTime;
    private final Long referenceEpochMillis;
    private final String timeZoneId;
    private final List<Assumption> assumptions;
    private final int errorStart;
    private final int errorEnd;

    AlarmParseResult(ErrorCode code, ScheduleTaskBean task, String next, Calendar reference,
                     List<Assumption> assumptions, int start, int end) {
        this.errorCode = code; this.task = task; this.nextTriggerTime = next;
        referenceEpochMillis = reference == null ? null : reference.getTimeInMillis();
        timeZoneId = reference == null ? null : reference.getTimeZone().getID();
        this.assumptions = Collections.unmodifiableList(new ArrayList<>(assumptions));
        errorStart = start; errorEnd = end;
    }
    public boolean isSuccess() { return errorCode == ErrorCode.NONE; }
    public ErrorCode getErrorCode() { return errorCode; }
    public String getMessage() { return errorCode.getMessage(); }
    public ScheduleTaskBean getTask() { return task; }
    public String getNextTriggerTime() { return nextTriggerTime; }
    public String getEventTime() { return task == null ? null : task.getEventDateTime(); }
    public Long getReferenceEpochMillis() { return referenceEpochMillis; }
    public String getTimeZoneId() { return timeZoneId; }
    public List<Assumption> getAssumptions() { return assumptions; }
    /** UTF-16 source offsets, end exclusive; -1 means no precise source span is available. */
    public int getErrorStart() { return errorStart; }
    public int getErrorEnd() { return errorEnd; }
}
