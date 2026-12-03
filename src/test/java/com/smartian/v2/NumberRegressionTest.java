package com.smartian.v2;

import com.smartian.v2.utils.DateTimeHelper;
import static com.smartian.v2.ParserRegressionTest.*;

public final class NumberRegressionTest {
    private static String number(int value) {
        if (value < 10000) return small(value, true);
        int remainder = value % 10000;
        return small(value / 10000, true) + "万" + (remainder == 0 ? "" : (remainder < 1000 ? "零" : "") + small(remainder, false));
    }
    /** Independent positional renderer used as an oracle for the integer parser. */
    private static String small(int value, boolean omitLeadingOne) {
        if (value == 0) return "零";
        String digits = "零一二三四五六七八九";
        String[] units = {"千", "百", "十", ""};
        int divisor = 1000;
        StringBuilder output = new StringBuilder();
        boolean zero = false;
        for (String unit : units) {
            int digit = value / divisor;
            value %= divisor;
            if (digit != 0) {
                if (zero) output.append('零');
                if (!(omitLeadingOne && output.length() == 0 && divisor == 10 && digit == 1)) output.append(digits.charAt(digit));
                output.append(unit); zero = false;
            } else if (output.length() > 0 && value != 0) zero = true;
            divisor /= 10;
        }
        return output.toString();
    }
    public static void run() throws Exception {
        equal("", DateTimeHelper.replaceChineseNumberToArbirc(null));
        equal("2027年3月25日", DateTimeHelper.replaceChineseNumberToArbirc("二〇二七年三月二十五日"));
        equal("0027", DateTimeHelper.replaceChineseNumberToArbirc("零〇二七"));
        equal("普通会议标题", DateTimeHelper.replaceChineseNumberToArbirc("普通会议标题"));
        equal("105", DateTimeHelper.replaceChineseNumberToArbirc("一百零五"));
        equal("10003", DateTimeHelper.replaceChineseNumberToArbirc("一万零三"));
        equal("3020", DateTimeHelper.replaceChineseNumberToArbirc("三千零二十"));
        equal("120", DateTimeHelper.replaceChineseNumberToArbirc("一百二"));
        equal("13000", DateTimeHelper.replaceChineseNumberToArbirc("一万三"));
        equal("1200000", DateTimeHelper.replaceChineseNumberToArbirc("一百二万"));
        equal("220", DateTimeHelper.replaceChineseNumberToArbirc("两百俩十"));
        equal("10003", DateTimeHelper.replaceChineseNumberToArbirc("1万0003"));
        for (int i = 0; i < 20000; i++) equal(String.valueOf(i), DateTimeHelper.replaceChineseNumberToArbirc(number(i)));
        java.util.Random random = new java.util.Random(137);
        for (int i = 0; i < 2000; i++) {
            int value = random.nextInt(100000000);
            equal(String.valueOf(value), DateTimeHelper.replaceChineseNumberToArbirc(number(value)));
        }
        java.time.LocalDateTime reference = java.time.LocalDateTime.of(2026, 12, 3, 10, 30);
        java.time.format.DateTimeFormatter format = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        for (int minutes : new int[] {0, 5, 10, 15, 105, 120, 1003, 3020, 10003, 13000}) {
            alarm(format.format(reference.plusMinutes(minutes)), number(minutes) + "分钟后提醒我", format.format(reference));
        }
        alarm(format.format(reference.plusSeconds(10003)), "一万零三秒后提醒我", format.format(reference));
        alarm(format.format(reference.plusSeconds(13000)), "一万三秒后提醒我", format.format(reference));
        alarm(format.format(reference.plusMinutes(120)), "一百二分钟后提醒我", format.format(reference));
        alarm(format.format(reference.plusDays(105)), "一百零五天后提醒我", format.format(reference));
        alarm(format.format(reference.plusMinutes(15)), "一刻后提醒我", format.format(reference));
        alarm(format.format(reference.plusMinutes(30)), "半小时后提醒我", format.format(reference));
        alarm("2026-12-04 03:15", "明天三点一刻提醒我", format.format(reference));
        equal(AlarmParseResult.ErrorCode.AMBIGUOUS_NUMBER, AlarmParser.parseDetailed("一千二三秒后提醒我", at(format.format(reference))).getErrorCode());
        equal(AlarmParseResult.ErrorCode.INVALID_NUMBER, AlarmParser.parseDetailed("十百秒后提醒我", at(format.format(reference))).getErrorCode());
        equal(AlarmParseResult.ErrorCode.INVALID_NUMBER, AlarmParser.parseDetailed("999999999999秒后提醒我", at(format.format(reference))).getErrorCode());
        equal(AlarmParseResult.ErrorCode.INVALID_NUMBER, AlarmParser.parseDetailed("九999999999999999999999万秒后提醒我", at(format.format(reference))).getErrorCode());
        equal(AlarmParseResult.ErrorCode.INVALID_REPEAT, AlarmParser.parseDetailed("每2俩天上午九点提醒我", at(format.format(reference))).getErrorCode());
        for (String invalid : new String[] {"负五分钟后提醒我", "-5分钟后提醒我", "1.5小时后提醒我", "一点五小时后提醒我", "每天负五分钟后提醒我"}) {
            equal(AlarmParseResult.ErrorCode.INVALID_NUMBER, AlarmParser.parseDetailed(invalid, at(format.format(reference))).getErrorCode());
        }
        for (String invalidClock : new String[] {"明天一百二点提醒我", "明天三点一百零五分提醒我", "明天三点四刻提醒我"}) {
            equal(AlarmParseResult.ErrorCode.INVALID_TIME, AlarmParser.parseDetailed(invalidClock, at(format.format(reference))).getErrorCode());
        }
        alarm("2026-12-04 03:15", "明天三点十五提醒我", format.format(reference));
        alarm("2026-12-04 03:00", "明天仨点提醒我", format.format(reference));
        alarm(format.format(reference.plusDays(120).withHour(9).withMinute(0)), "每一百二十天上午九点提醒我", format.format(reference));
        alarm("2026-12-23 08:20", "2027年1月1日上午九点开会，提前一万三分钟提醒我", format.format(reference));
        for (String invalidDate : new String[] {"一千二月1日上午九点提醒我", "3月一千二日上午九点提醒我"}) {
            equal(AlarmParseResult.ErrorCode.INVALID_DATE, AlarmParser.parseDetailed(invalidDate, at(format.format(reference))).getErrorCode());
        }
        for (int month = 0; month < 24; month++) for (int hour : new int[] {0, 10, 23}) {
            java.time.LocalDateTime instant = java.time.LocalDateTime.of(2026, 1, 1, hour, 59, 37).plusMonths(month);
            java.util.Calendar captured = at(format.format(instant));
            captured.set(java.util.Calendar.SECOND, 37); captured.set(java.util.Calendar.MILLISECOND, 789);
            equal(format.format(instant.plusMinutes(30)), AlarmParser.parseDetailed("半小时后提醒我", captured).getNextTriggerTime());
            equal(format.format(instant.plusSeconds(30)), AlarmParser.parseDetailed("半分钟后提醒我", captured).getNextTriggerTime());
        }
    }
}
