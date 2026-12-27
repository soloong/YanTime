package com.smartian.v2;

import com.smartian.v2.model.ScheduleTaskBean;
import com.smartian.v2.utils.DateTimeResultFilter;
import java.io.*;
import static com.smartian.v2.ParserRegressionTest.*;

public final class SentenceRegressionTest {
    private static void subject(String expectedTime, String expectedSubject, String source) throws Exception {
        AlarmParseResult parsed = AlarmParser.parseDetailed(source, at("2026-12-03 10:30"));
        equal(expectedTime, parsed.getNextTriggerTime());
        equal(expectedSubject, parsed.getTask().getSubjectText());
        equal(expectedSubject, DateTimeResultFilter.findSubject(source, parsed.getTask()));
    }

    public static void run() throws Exception {
        alarm("2026-03-24 17:00", "3月25日上午开会，24日下午五点提醒我准备", "2026-03-01 10:30");
        alarm("2026-03-24 17:00", "3月25日上午开会，3月24日下午五点提醒我准备", "2026-03-01 10:30");
        alarm("2026-12-04 14:30", "明天下午三点开会，提前半小时提醒我", "2026-12-03 10:30");
        alarm("2026-12-04 14:30", "明天下午三点开会提前半小时提醒我", "2026-12-03 10:30");
        alarm("2026-12-04 14:30", "提前半小时提醒我明天下午三点开会", "2026-12-03 10:30");
        alarm(null, "昨天下午三点开会，提前半小时提醒我", "2026-12-26 11:42");
        alarm(null, "昨天开会，提前半小时提醒我", "2026-12-26 11:42");
        alarm("2026-12-27 10:00", "昨天九点开会，不对，改成明天十点提醒我", "2026-12-26 11:42");
        alarm(null, "明天九点开会，不对，改成昨天十点提醒我", "2026-12-26 11:42");
        alarm("2026-12-27 09:00", "明天九点提醒我整理昨天开会的纪要", "2026-12-26 11:42");
        alarm("2026-12-26 15:00", "15:00提醒我整理昨天开会的纪要", "2026-12-26 11:42");
        alarm("2026-12-27 11:42", "一天后提醒我整理昨日开会的纪要", "2026-12-26 11:42");
        alarm(null, "昨天下午三点开会，提前半小时提醒我", "2027-01-01 00:10");
        alarm(null, "昨天下午三点开会，提前半小时提醒我", "2028-03-01 00:10");
        alarm("2026-12-04 13:30", "明天下午三点开会，提前一小时三十分钟提醒我", "2026-12-03 10:30");
        alarm("2026-12-03 15:00", "明天下午三点开会，提前一天提醒我", "2026-12-03 10:30");
        alarm("2026-12-03 23:30", "明天凌晨一点开会，提前一个半小时提醒我", "2026-12-03 10:30");
        alarm("2026-12-05 17:00", "周六晚上聚餐，下午五点提醒我买菜", "2026-12-03 10:30");
        alarm("2026-12-04 10:00", "明天九点，不对，改成十点提醒我", "2026-12-03 10:30");
        alarm("2026-12-04 10:00", "明天九点改成十点提醒我", "2026-12-03 10:30");
        alarm("2026-12-04 16:00", "明天下午三点，不对，改成四点提醒我", "2026-12-03 10:30");
        alarm("2026-12-04 16:00", "今天下午三点，啊不明天下午四点提醒我", "2026-12-03 10:30");
        alarm("2026-12-04 16:00", "今天下午三点，啊，不，明天下午四点提醒我", "2026-12-03 10:30");
        alarm("2026-12-03 15:00", "明天下午四点啊不今天下午三点提醒我", "2026-12-03 10:30");
        alarm("2026-12-04 16:00", "昨天开会，今天下午三点或者明天下午四点提醒我", "2026-12-03 10:30");
        alarm("2026-12-04 16:00", "今天下午三点提醒我或者明天下午四点", "2026-12-03 10:30");
        alarm("2026-12-04 16:00", "明天下午三点或者四点提醒我", "2026-12-03 10:30");
        alarm("2026-12-04 10:30", "今天或者明天提醒我", "2026-12-03 10:30");
        AlarmParseResult alternative = AlarmParser.parseDetailed("今天下午三点或者明天下午四点提醒我开会",
                at("2026-12-03 10:30"));
        equal(null, alternative.getEventTime());
        equal("开会", alternative.getTask().getSubjectText());
        equal(true, alternative.getAssumptions().contains(AlarmParseResult.Assumption.TIME_CORRECTED));
        AlarmParseResult taskOptions = AlarmParser.parseDetailed("明天九点提醒我买面包或者三份蛋糕", at("2026-12-03 10:30"));
        equal("2026-12-04 09:00", taskOptions.getNextTriggerTime());
        equal("买面包或者三份蛋糕", taskOptions.getTask().getSubjectText());
        subject("2026-12-04 09:00", "买牛奶、鸡蛋，顺便取快递", "明天九点提醒我买牛奶、鸡蛋，顺便取快递");
        subject("2026-12-04 09:00", "整理今天开会的纪要", "明天九点提醒我，整理今天开会的纪要");
        subject("2026-12-04 09:00", "买牛奶和鸡蛋", "明天九点，买牛奶和鸡蛋");
        subject("2026-12-04 09:00", "有氧训练", "明天九点提醒我有氧训练");
        subject("2026-12-04 09:00", "三点会议的议程", "明天九点提醒我三点会议的议程");
        subject("2026-12-04 09:00", "提前半小时到场", "明天九点提醒我提前半小时到场");
        subject("2026-12-04 09:00", "把会议时间改成十点", "明天九点提醒我把会议时间改成十点");
        subject("2026-12-04 09:00", "买菜，晚上七点聚餐", "明天九点提醒我买菜，晚上七点聚餐");
        subject("2026-12-04 14:30", "做下午茶", "明天下午三点做下午茶，提前半小时提醒我");
        subject("2026-12-04 15:00", "做下午茶", "明天下午三点做下午茶");
        subject("2026-12-04 10:00", "准备材料，联系王五", "明天九点开会，啊不明天十点，提醒我准备材料，联系王五");
        subject("2026-12-05 10:00", "买药，今天的药没了", "明天九点提醒我买药，今天的药没了，啊不后天十点");
        AlarmParseResult range = AlarmParser.parseDetailed("明天上午九点半到十点提醒我", at("2026-12-03 10:30"));
        equal(false, range.getAssumptions().contains(AlarmParseResult.Assumption.TIME_CORRECTED));
        alarm("2026-12-05 09:00", "明天九点提醒我开会，改成后天", "2026-12-03 10:30");
        alarm("2026-12-04 10:00", "明天九点提醒我开会，改成十点", "2026-12-03 10:30");
        alarm("2026-12-04 11:00", "明天九点，不对，十点，改成十一点提醒我", "2026-12-03 10:30");
        alarm("2026-12-04 17:00", "明天下午五点提醒我买菜，晚上七点聚餐", "2026-12-03 10:30");
        alarm(null, "明天九点提醒我开会，后天十点提醒我跑步", "2026-12-03 10:30");
        alarm(null, "明天九点，不对", "2026-12-03 10:30");
        alarm(null, "提前半小时提醒我", "2026-12-03 10:30");
        alarm(null, "明天下午三点开会，提前负三分钟提醒我", "2026-12-03 10:30");
        alarm(null, "今天下午三点开会，提前半小时提醒我", "2026-12-03 14:45");
        alarm(null, "3月25日上午开会，24日下午五点提醒我准备", "2026-03-25 07:00");
        alarm("2026-12-04 14:30", "每天下午三点开会，提前半小时提醒我", "2026-12-03 14:45");
        alarm("2027-04-04 23:30", "每年清明凌晨零点，提前半小时提醒我扫墓", "2026-12-03 10:30");
        alarm("2026-04-05 20:00", "清明上午九点，不对，改成晚上八点提醒我扫墓", "2026-04-05 10:30");

        alarm("2026-12-04 14:00", "明天下午三点开会下午两点提醒我", "2026-12-03 10:30");
        alarm("2026-03-24 17:00", "3月25日上午开会24日下午五点提醒我准备", "2026-03-01 10:30");
        alarm("2026-12-05 17:00", "周六晚上聚餐下午五点提醒我买菜", "2026-12-03 10:30");
        alarm("2026-12-04 08:30", "明天九点开会八点半提醒我", "2026-12-03 10:30");
        alarm("2026-12-04 09:00", "明天九点提醒我十点开会", "2026-12-03 10:30");
        alarm(null, "明天九点提醒我开会后天十点提醒我跑步", "2026-12-03 10:30");
        alarm("2026-12-04 09:00", "明天九点提醒我提前准备", "2026-12-03 10:30");
        alarm("2026-12-04 09:00", "明天九点提醒我把名字改成张三", "2026-12-03 10:30");
        alarm("2026-12-04 14:30", "明天下午三点提醒我开会，提前半小时", "2026-12-03 10:30");
        alarm("2026-12-04 14:00", "明天下午三点开会，提前半小时提醒我，不对，提前一小时", "2026-12-03 10:30");

        alarm("2026-12-05 21:00", "每隔两天晚上十一点开会，提前两小时提醒我", "2026-12-03 22:00");
        alarm("2027-01-31 08:30", "每月31号上午九点发工资，提前半小时提醒我", "2026-12-31 08:45");
        alarm("2026-12-17 08:30", "每隔两周星期四上午九点开会，提前半小时提醒我", "2026-12-03 08:45");
        alarm("2027-04-04 23:30", "清明凌晨零点，提前半小时提醒我", "2026-04-04 23:45");
        alarm(null, "今年清明凌晨零点，提前半小时提醒我", "2026-04-04 23:45");
        alarm(null, "九点开会，八点半提醒我", "2026-12-03 08:45");
        alarm("2026-12-04 07:00", "九点开会，提前两小时提醒我", "2026-12-03 08:00");

        alarm("2026-12-04 13:30", "明天下午三点开会，提前一小时半提醒我", "2026-12-03 10:30");
        alarm(null, "明天下午三点开会，提前一小时二十秒提醒我", "2026-12-03 10:30");
        alarm(null, "明天下午三点开会，提前999999999天提醒我", "2026-12-03 10:30");
        ScheduleTaskBean explicitReminder = AlarmParser.parse("明天下午三点开会，下午两点提醒我", at("2026-12-03 10:30"));
        equal("2026-12-04 15:00", explicitReminder.getEventDateTime());
        ScheduleTaskBean requestBeforeEvent = AlarmParser.parse("明天九点提醒我十点开会", at("2026-12-03 10:30"));
        equal("2026-12-04 10:00", requestBeforeEvent.getEventDateTime());
        equal("开会", DateTimeResultFilter.findSubject(requestBeforeEvent.getSourceText(), requestBeforeEvent));

        alarm("2026-12-04 15:00", "明天三点，不对，改成下午提醒我", "2026-12-03 10:30");
        alarm("2026-12-05 10:00", "不是明天九点提醒我，而是后天十点提醒我", "2026-12-03 10:30");
        // Independent java.time oracle for offsets, including midnight and already-past reminders.
        java.time.format.DateTimeFormatter format = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        java.time.LocalDateTime reference = java.time.LocalDateTime.of(2026, 12, 3, 10, 30);
        for (int hour = 0; hour < 24; hour++) for (int minutes : new int[] {0, 15, 30, 90, 1500}) {
            java.time.LocalDateTime reminder = java.time.LocalDateTime.of(2026, 12, 4, hour, 0).minusMinutes(minutes);
            String expected = reminder.isBefore(reference) ? null : format.format(reminder);
            for (String separator : new String[] {"，", "", ";"}) {
                alarm(expected, "明天" + hour + "点开会" + separator + "提前" + minutes + "分钟提醒我", format.format(reference));
            }
        }

        alarm("2026-03-25 09:00", "3月25日上午，大概9点提醒我去跑步", "2026-03-01 10:30");
        alarm("2026-12-05 17:10", "星期六下午去参加聚会，下午5点过10分提醒我", "2026-12-03 10:30");
        alarm("2026-03-24 14:00", "3月25日有会，3月24日下午提醒我做准备", "2026-03-01 10:30");
        java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newFixedThreadPool(4);
        try {
            java.util.List<java.util.concurrent.Future<String>> pending = new java.util.ArrayList<>();
            for (int i = 0; i < 24; i++) {
                final String now = i % 2 == 0 ? "2026-12-03 10:30" : "2027-01-01 10:30";
                pending.add(executor.submit(() -> DateTimeResultFilter.getClosestDateTime(
                        AlarmParser.parse("明天下午三点开会提前半小时提醒我", at(now)), at(now))));
            }
            for (int i = 0; i < pending.size(); i++) equal(i % 2 == 0 ? "2026-12-04 14:30" : "2027-01-02 14:30", pending.get(i).get());
        } finally { executor.shutdown(); }

        alarm("2026-12-04 14:15", "明天下午三点开会，提前三刻钟提醒我", "2026-12-03 10:30");
        alarm("2026-12-04 13:40", "明天下午三点开会，提前一小时二十分提醒我", "2026-12-03 10:30");
        alarm("2027-02-04 09:00", "清明上午九点提醒我，改成立春", "2026-12-03 10:30");

        alarm(null, "明天下午三点开会，提前一天上午九点提醒我", "2026-12-03 08:00");
        final int interceptorId = 710321;
        com.smartian.v2.filters.TextParserInterceptorManager manager = com.smartian.v2.filters.TextParserInterceptorManager.getInstance();
        manager.register(interceptorId, new com.smartian.v2.filters.IDateTimeNodeInterceptor() {
            public boolean isSupportedRepeatType(int repeatType) { return true; }
            public java.util.List<com.smartian.v2.model.DateTimeNode> handleOnIntercept(AbstractTextParser parser, int repeatType,
                    java.util.List<com.smartian.v2.model.DateTimeNode> nodes) {
                if (parser.getSourceText().contains("项目日")) {
                    com.smartian.v2.model.DateTimeNode date = new com.smartian.v2.model.DateTimeNode();
                    date.text = "项目日"; date.index = parser.getSourceText().indexOf(date.text); date.resultText = "2026-12-07";
                    nodes.add(date);
                }
                return nodes;
            }
        });
        try { alarm("2026-12-07 14:30", "项目日下午三点开会，提前半小时提醒我", "2026-12-03 10:30"); }
        finally { manager.unregister(interceptorId); }

        for (String source : new String[] {"明天三点，不对，改成下午提醒我", "3月25日上午开会，24日下午五点提醒我准备",
                "明天下午三点开会，提前半小时提醒我", "明天九点提醒我开会，改成十点"}) {
            ScheduleTaskBean spans = AlarmParser.parse(source, at("2026-03-01 10:30"));
            for (com.smartian.v2.model.DateTimeNode node : spans.getDateTimeNodes()) {
                if (node.text != null && !node.text.isEmpty()) equal(node.text, source.substring(node.index, node.index + node.text.length()));
            }
        }

        ScheduleTaskBean task = AlarmParser.parse("明天下午三点开会，提前半小时提醒我", at("2026-12-03 10:30"));
        equal("2026-12-04 15:00", task.getEventDateTime());
        equal("开会", DateTimeResultFilter.findSubject(task.getSourceText(), task));
        ScheduleTaskBean prepare = AlarmParser.parse("3月25日上午开会，24日下午五点提醒我准备", at("2026-03-01 10:30"));
        equal("准备", DateTimeResultFilter.findSubject(prepare.getSourceText(), prepare));
        ScheduleTaskBean corrected = AlarmParser.parse("明天九点提醒我开会，改成十点", at("2026-12-03 10:30"));
        equal("开会", DateTimeResultFilter.findSubject(corrected.getSourceText(), corrected));

        ScheduleTaskBean recurring = AlarmParser.parse("每年清明凌晨零点，提前半小时提醒我扫墓", at("2026-12-03 10:30"));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        new ObjectOutputStream(bytes).writeObject(recurring);
        ScheduleTaskBean restored = (ScheduleTaskBean) new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray())).readObject();
        equal("2028-04-03 23:30", DateTimeResultFilter.getClosestDateTime(restored, at("2028-01-01 10:30")));
        equal("2029-04-03 23:30", DateTimeResultFilter.getClosestDateTime(restored, at("2028-04-04 00:00")));
        // The original factory entry also uses the composition layer.
        try (com.smartian.v2.utils.ParserTime.Scope ignored = com.smartian.v2.utils.ParserTime.at(at("2026-12-03 10:30"))) {
            equal("2026-12-04 10:00", TextParserFactory.createParser("明天九点，不对，改成十点提醒我").getScheduleTaskBean().getDateTime());
        }
    }
}
