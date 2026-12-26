package com.smartian.asrclock.demo;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.concurrent.atomic.AtomicReference;

/** Uses platform instrumentation, with no external test-runner dependency. */
public final class DemoSmokeInstrumentation extends Instrumentation {
    private MainActivity activity;
    private int checks;
    @Override public void onCreate(Bundle arguments) { super.onCreate(arguments); start(); }
    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            Intent launch = new Intent(getTargetContext(), MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity = (MainActivity) startActivitySync(launch);
            awaitResult();
            AtomicReference<Boolean> currentTime = new AtomicReference<>();
            runOnMainSync(() -> currentTime.set(((android.widget.CheckBox) activity.findViewById(R.id.use_now)).isChecked()));
            check(currentTime.get(), "Fresh launch must use current time");
            check(text(R.id.parse_feedback).contains("基准：当前时间"), "Current reference must be visible near parse button");
            for (int i = 0; i < DemoSamples.ALL.size(); i++) {
                final int index = i;
                runOnMainSync(() -> ((LinearLayout) activity.findViewById(R.id.samples_row)).getChildAt(index).performClick());
                awaitResult();
                DemoSamples.Sample sample = DemoSamples.ALL.get(i);
                check(text(R.id.status).contains("符合示例预期"), sample.name + " status: " + text(R.id.status));
                check(text(R.id.next_time).equals(sample.expectedTime == null ? "—" : sample.expectedTime), sample.name + " result: " + text(R.id.next_time));
            }
            selectFirst();
            runOnMainSync(() -> ((EditText) activity.findViewById(R.id.source_input)).setText("明天九点提醒我"));
            check(text(R.id.next_time).equals("—"), "Stale result after editing");
            check(text(R.id.parse_feedback).contains("输入已更新"), "Edited input needs visible feedback");
            AtomicReference<Boolean> enabled = new AtomicReference<>();
            runOnMainSync(() -> enabled.set(((Button) activity.findViewById(R.id.copy_button)).isEnabled()));
            check(!enabled.get(), "Copy must be disabled for changed input");
            runOnMainSync(() -> activity.findViewById(R.id.parse_button).performClick()); awaitResult();
            check(text(R.id.next_time).equals("2026-12-04 09:00"), "Manual input");
            check(text(R.id.parse_feedback).contains("2026-12-04 09:00"), "Result feedback near parse button");
            awaitVisibleResult();
            runOnMainSync(() -> {
                ((EditText) activity.findViewById(R.id.reference_input)).setText("2026-02-30 10:30");
                activity.findViewById(R.id.parse_button).performClick();
            });
            check(text(R.id.status).equals("基准时间无效"), "Invalid reference must be rejected");
            check(text(R.id.parse_feedback).contains("基准时间无效"), "Invalid reference feedback near parse button");
            selectFirst();
            runOnMainSync(() -> activity.findViewById(R.id.batch_button).performClick());
            long deadline = SystemClock.uptimeMillis() + 6000;
            while (!hasText(getUiAutomation().getRootInActiveWindow(), "示例验收 12/12") && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50);
            check(hasText(getUiAutomation().getRootInActiveWindow(), "示例验收 12/12"), "Batch validation dialog");
            getUiAutomation().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK);
            result.putString("summary", checks + " UI checks passed; " + DemoSamples.ALL.size() + " samples matched");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable failure) {
            result.putString("failure", failure.toString()); finish(Activity.RESULT_CANCELED, result);
        }
    }
    private void selectFirst() {
        runOnMainSync(() -> ((LinearLayout) activity.findViewById(R.id.samples_row)).getChildAt(0).performClick()); awaitResult();
    }
    private void awaitResult() {
        long deadline = SystemClock.uptimeMillis() + 6000;
        while (SystemClock.uptimeMillis() < deadline) {
            String value = text(R.id.status);
            if (!value.equals("解析中…") && !value.startsWith("输入已更新")) return;
            SystemClock.sleep(30);
        }
        throw new AssertionError("Timed out: " + text(R.id.status));
    }
    private String text(int id) {
        AtomicReference<String> value = new AtomicReference<>();
        runOnMainSync(() -> value.set(((TextView) activity.findViewById(id)).getText().toString()));
        return value.get();
    }
    private void awaitVisibleResult() {
        long deadline = SystemClock.uptimeMillis() + 3000;
        AtomicReference<Boolean> visible = new AtomicReference<>(false);
        while (SystemClock.uptimeMillis() < deadline) {
            runOnMainSync(() -> {
                android.view.View result = activity.findViewById(R.id.next_time);
                android.graphics.Rect rect = new android.graphics.Rect();
                visible.set(result.getGlobalVisibleRect(rect) && rect.height() == result.getHeight());
            });
            if (visible.get()) break;
            SystemClock.sleep(30);
        }
        check(visible.get(), "Manual parse must scroll the next reminder into view");
    }
    private void check(boolean value, String message) { checks++; if (!value) throw new AssertionError(message); }
    private boolean hasText(AccessibilityNodeInfo node, String expected) {
        if (node == null) return false;
        try {
            if (expected.contentEquals(node.getText() == null ? "" : node.getText())) return true;
            for (int i = 0; i < node.getChildCount(); i++) if (hasText(node.getChild(i), expected)) return true;
            return false;
        } finally { node.recycle(); }
    }
}
