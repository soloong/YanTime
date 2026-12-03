package com.smartian.v2;

import com.smartian.v2.model.ScheduleTaskBean;
import com.smartian.v2.utils.DateTimeHelper;
import java.util.Arrays;
import java.util.Calendar;
import java.util.TimeZone;

/** Small repeatable local benchmark, not a substitute for measurements on target hardware. */
public final class ParserBenchmark {
    private static volatile long sink;
    private static final String[] NUMBERS = {"三点二十五分", "一百零五分钟后", "一万零三秒后", "二〇二七年", "三千零二十秒后", "普通会议标题"};
    private static final String[] SENTENCES = {"明天下午三点提醒我开会", "清明上午九点提醒我", "每月31号上午九点提醒我",
            "每隔两周星期四上午九点提醒我", "明天下午三点开会提前半小时提醒我", "明天九点，不对，改成十点提醒我"};
    public static void main(String[] args) {
        final Calendar reference = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"));
        reference.clear(); reference.set(2026, Calendar.DECEMBER, 3, 10, 30);
        System.out.println("java=" + System.getProperty("java.version") + " os=" + System.getProperty("os.name"));
        measure("number-conversion", NUMBERS.length, () -> {
            for (String value : NUMBERS) sink += DateTimeHelper.replaceChineseNumberToArbirc(value).length();
        });
        measure("alarm-parse", SENTENCES.length, () -> {
            for (String value : SENTENCES) {
                ScheduleTaskBean task = AlarmParser.parse(value, reference);
                sink += task == null ? 0 : task.getDateTime().length();
            }
        });
        System.out.println("checksum=" + sink);
    }
    private static void measure(String label, int cases, Runnable operation) {
        final int iterations = 80;
        for (int warmup = 0; warmup < 4; warmup++) for (int i = 0; i < iterations; i++) operation.run();
        long[] samples = new long[9];
        for (int round = 0; round < samples.length; round++) {
            long started = System.nanoTime();
            for (int i = 0; i < iterations; i++) operation.run();
            samples[round] = (System.nanoTime() - started) / (iterations * cases);
        }
        Arrays.sort(samples);
        System.out.println(label + " median_ns_per_case=" + samples[4] + " slowest_round_ns_per_case=" + samples[8]);
    }
}
