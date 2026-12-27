package com.smartian.asrclock.demo;

import com.smartian.v2.AlarmParseResult;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class DemoSamples {
    private DemoSamples() {}
    public static final class Sample {
        public final String name, source, reference, expectedTime;
        public final AlarmParseResult.ErrorCode expectedCode;
        Sample(String name, String source, String reference, String expectedTime, AlarmParseResult.ErrorCode expectedCode) {
            this.name = name; this.source = source; this.reference = reference;
            this.expectedTime = expectedTime; this.expectedCode = expectedCode;
        }
        public boolean matches(AlarmParseResult result) {
            return result.getErrorCode() == expectedCode && java.util.Objects.equals(expectedTime, result.getNextTriggerTime());
        }
    }
    private static Sample ok(String name, String source, String reference, String expected) {
        return new Sample(name, source, reference, expected, AlarmParseResult.ErrorCode.NONE);
    }
    private static Sample error(String name, String source, String reference, AlarmParseResult.ErrorCode expected) {
        return new Sample(name, source, reference, null, expected);
    }
    public static final List<Sample> ALL = Collections.unmodifiableList(Arrays.asList(
            ok("提前提醒", "明天下午三点开会，提前半小时提醒我", "2026-12-03 10:30", "2026-12-04 14:30"),
            ok("清明跨年", "清明上午九点提醒我扫墓", "2027-04-06 10:30", "2028-04-04 09:00"),
            ok("年度节气", "每年清明凌晨零点，提前半小时提醒我扫墓", "2026-12-03 10:30", "2027-04-04 23:30"),
            ok("每月31号", "每月31号上午九点提醒我对账", "2026-02-01 10:30", "2026-03-31 09:00"),
            ok("农历春节", "春节上午九点提醒我拜年", "2026-12-03 10:30", "2027-02-06 09:00"),
            ok("省略月份", "3月25日上午开会，24日下午五点提醒我准备", "2026-03-01 10:30", "2026-03-24 17:00"),
            ok("纠正时间", "明天九点，不对，改成十点提醒我开会", "2026-12-03 10:30", "2026-12-04 10:00"),
            ok("无标点", "周六晚上聚餐下午五点提醒我买菜", "2026-12-03 10:30", "2026-12-05 17:00"),
            ok("口语数字", "一百二分钟后提醒我喝水", "2026-12-03 10:30", "2026-12-03 12:30"),
            error("日期错误", "2027年2月29日上午九点提醒我", "2026-12-03 10:30", AlarmParseResult.ErrorCode.INVALID_DATE),
            error("时间已过", "今年清明上午九点提醒我", "2026-12-03 10:30", AlarmParseResult.ErrorCode.PAST_TIME),
            error("昨日已过", "昨天下午开会，提前半小时提醒我的", "2026-12-26 11:42", AlarmParseResult.ErrorCode.PAST_TIME),
            ok("指定明天提醒", "昨天下午开会，明天提前半小时提醒我的", "2026-12-26 11:42", "2026-12-27 13:30"),
            error("月日已过", "12月26日下午开会，提前半小时提醒我", "2026-12-27 11:42", AlarmParseResult.ErrorCode.PAST_TIME),
            ok("现在提醒", "12月26日下午开会，现在就提醒我", "2026-12-27 11:42", "2026-12-27 11:42"),
            error("多个提醒", "明天九点提醒我开会，后天十点提醒我跑步", "2026-12-03 10:30", AlarmParseResult.ErrorCode.MULTIPLE_REMINDERS)
    ));
}
