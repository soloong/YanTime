package com.smartian.asrclock.demo;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import com.smartian.v2.AlarmParseResult;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int VOICE = 20;
    private static final String[] ZONES = {"Asia/Shanghai", "UTC", "America/New_York"};
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private EditText source, reference;
    private CheckBox useNow;
    private Spinner zone;
    private TextView status, nextTime, details, assumptions, occurrences, referenceNote;
    private Button copyButton, jsonButton, batchButton;
    private LinearLayout samplesRow;
    private DemoEngine.Run lastRun;
    private DemoSamples.Sample selectedSample;
    private String submittedSignature;
    private int generation;
    private boolean updating, ready;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        source = findViewById(R.id.source_input); reference = findViewById(R.id.reference_input);
        useNow = findViewById(R.id.use_now); zone = findViewById(R.id.timezone);
        status = findViewById(R.id.status); nextTime = findViewById(R.id.next_time);
        details = findViewById(R.id.details); assumptions = findViewById(R.id.assumptions);
        occurrences = findViewById(R.id.occurrences); referenceNote = findViewById(R.id.reference_note);
        copyButton = findViewById(R.id.copy_button); jsonButton = findViewById(R.id.json_button);
        batchButton = findViewById(R.id.batch_button); samplesRow = findViewById(R.id.samples_row);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, ZONES);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        zone.setAdapter(adapter);
        zone.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { formChanged(); }
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        TextWatcher watcher = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) { formChanged(); }
            public void afterTextChanged(Editable value) {}
        };
        source.addTextChangedListener(watcher); reference.addTextChangedListener(watcher);
        useNow.setOnCheckedChangeListener((button, checked) -> { updateReferenceMode(); formChanged(); });
        findViewById(R.id.parse_button).setOnClickListener(v -> parse());
        findViewById(R.id.voice_button).setOnClickListener(v -> voice());
        findViewById(R.id.date_button).setOnClickListener(v -> pickDate());
        findViewById(R.id.time_button).setOnClickListener(v -> pickTime());
        copyButton.setOnClickListener(v -> { if (lastRun != null) copy(lastRun.summary()); });
        jsonButton.setOnClickListener(v -> showJson());
        batchButton.setOnClickListener(v -> validateSamples());
        for (DemoSamples.Sample sample : DemoSamples.ALL) {
            Button button = new Button(this);
            button.setText(sample.name); button.setTextSize(12); button.setAllCaps(false);
            button.setTextColor(Color.rgb(66, 93, 232));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(48));
            params.setMargins(0, 0, dp(6), 0); button.setLayoutParams(params);
            button.setOnClickListener(v -> selectSample(sample)); samplesRow.addView(button);
        }
        ready = true;
        if (state == null) {
            updating = true;
            source.setText(DemoSamples.ALL.get(0).source);
            reference.setText(DemoEngine.display(Calendar.getInstance(TimeZone.getTimeZone(ZONES[0]))));
            useNow.setChecked(true);
            updating = false; updateReferenceMode(); parse(false);
        }
        else {
            updating = true;
            source.setText(state.getString("source", "")); reference.setText(state.getString("reference", ""));
            zone.setSelection(state.getInt("zone", 0)); useNow.setChecked(state.getBoolean("now", false));
            int sample = state.getInt("sample", -1);
            selectedSample = sample >= 0 && sample < DemoSamples.ALL.size() ? DemoSamples.ALL.get(sample) : null;
            updating = false; updateReferenceMode(); parse(false);
        }
    }

    private void selectSample(DemoSamples.Sample sample) {
        selectSample(sample, true);
    }
    private void selectSample(DemoSamples.Sample sample, boolean revealResult) {
        updating = true; selectedSample = sample;
        source.setText(sample.source); reference.setText(sample.reference);
        zone.setSelection(0); useNow.setChecked(false);
        updating = false; updateReferenceMode(); parse(revealResult);
    }
    private String signature() {
        return source.getText() + "\n" + useNow.isChecked() + "\n" + zone.getSelectedItem() + "\n"
                + (useNow.isChecked() ? "" : reference.getText());
    }
    private void formChanged() {
        if (!ready || updating || signature().equals(submittedSignature)) return;
        generation++; lastRun = null; copyButton.setEnabled(false); jsonButton.setEnabled(false);
        status.setText("输入已更新 · 点击解析"); status.setTextColor(Color.rgb(109, 120, 144));
        feedback("输入已更新 · 点击解析");
        nextTime.setText("—"); details.setText(""); assumptions.setText(""); occurrences.setVisibility(View.GONE);
        if (selectedSample != null && (useNow.isChecked() || !source.getText().toString().equals(selectedSample.source)
                || !reference.getText().toString().equals(selectedSample.reference) || zone.getSelectedItemPosition() != 0)) selectedSample = null;
    }
    private void updateReferenceMode() {
        findViewById(R.id.reference_options).setVisibility(useNow.isChecked() ? View.GONE : View.VISIBLE);
        referenceNote.setText(useNow.isChecked() ? "以点击解析时的当前时刻为基准" : "固定基准用于复现示例 · 使用24小时制");
    }
    private Calendar capturedReference() {
        String zoneId = (String) zone.getSelectedItem();
        return useNow.isChecked() ? Calendar.getInstance(TimeZone.getTimeZone(zoneId))
                : DemoEngine.reference(reference.getText().toString(), zoneId);
    }
    private void parse() {
        parse(true);
    }
    private void feedback(String message) {
        ((TextView) findViewById(R.id.parse_feedback)).setText(message);
    }
    private void revealResult(int request) {
        ScrollView scroll = findViewById(R.id.scroll);
        scroll.post(() -> {
            if (request != generation || isFinishing() || isDestroyed()) return;
            scroll.smoothScrollTo(0, findViewById(R.id.result_card).getTop());
        });
    }
    private void parse(boolean showResult) {
        final int request = ++generation;
        final String text = source.getText().toString();
        final Calendar captured;
        try { captured = capturedReference(); }
        catch (IllegalArgumentException invalid) {
            lastRun = null; copyButton.setEnabled(false); jsonButton.setEnabled(false);
            status.setText("基准时间无效"); status.setTextColor(Color.rgb(181, 59, 65));
            feedback("基准时间无效，请检查日期和时刻");
            nextTime.setText("—"); details.setText(invalid.getMessage()); assumptions.setText("");
            occurrences.setVisibility(View.GONE); reference.setError(invalid.getMessage()); return;
        }
        reference.setError(null);
        submittedSignature = signature();
        final DemoSamples.Sample sample = selectedSample;
        lastRun = null; copyButton.setEnabled(false); jsonButton.setEnabled(false);
        status.setText("解析中…"); nextTime.setText("—"); details.setText(""); assumptions.setText(""); occurrences.setVisibility(View.GONE);
        feedback("解析中…");
        InputMethodManager keyboard = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        keyboard.hideSoftInputFromWindow(source.getWindowToken(), 0);
        worker.execute(() -> {
            final DemoEngine.Run run;
            try { run = DemoEngine.parse(text, captured); }
            catch (RuntimeException unexpected) {
                runOnUiThread(() -> {
                    if (request != generation || isFinishing() || isDestroyed()) return;
                    status.setText("Demo 执行失败"); details.setText(unexpected.getClass().getSimpleName());
                    feedback("Demo 执行失败");
                    if (showResult) revealResult(request);
                });
                return;
            }
            runOnUiThread(() -> {
                if (request != generation || isFinishing() || isDestroyed()) return;
                render(run, sample);
                feedback(parsedFeedback(run));
                if (showResult) revealResult(request);
            });
        });
    }
    private String parsedFeedback(DemoEngine.Run run) {
        String result = run.parsed.isSuccess() ? "解析完成 · " + run.parsed.getNextTriggerTime()
                : "解析未成功 · " + run.parsed.getMessage();
        return result + "\n基准：" + (useNow.isChecked() ? "当前时间 " : "固定时间 ") + run.reference + " · " + run.zone;
    }
    private void render(DemoEngine.Run run, DemoSamples.Sample sample) {
        lastRun = run;
        AlarmParseResult parsed = run.parsed;
        boolean expected = sample != null && sample.matches(parsed);
        status.setText((parsed.isSuccess() ? "解析成功" : "未能确定提醒时间")
                + (sample == null ? "" : expected ? " · 符合示例预期" : " · 与示例预期不同"));
        status.setTextColor(parsed.isSuccess() ? Color.rgb(35, 132, 107) : Color.rgb(181, 59, 65));
        nextTime.setText(parsed.isSuccess() ? parsed.getNextTriggerTime() : "—");
        StringBuilder description = new StringBuilder();
        if (parsed.isSuccess()) {
            description.append("主题  ").append(run.subject).append("\n周期  ").append(DemoEngine.repeat(parsed.getTask()));
            if (parsed.getEventTime() != null) description.append("\n事件  ").append(parsed.getEventTime());
        } else {
            description.append(parsed.getMessage()).append("\n错误码  ").append(parsed.getErrorCode());
            int start = parsed.getErrorStart(), end = parsed.getErrorEnd();
            if (start >= 0 && end > start && end <= run.source.length()) description.append("\n请检查  「").append(run.source, start, end).append("」");
        }
        description.append("\n基准  ").append(run.reference).append("\n时区  ").append(run.zone);
        description.append(String.format(Locale.ROOT, "\n解析耗时  %.2f ms", run.elapsedNanos / 1000000.0));
        details.setText(description);
        StringBuilder facts = new StringBuilder();
        if (parsed.isSuccess()) {
            for (AlarmParseResult.Assumption fact : parsed.getAssumptions()) {
                if (facts.length() > 0) facts.append('\n'); facts.append("• ").append(fact.getDescription());
            }
            if (facts.length() == 0) facts.append("无额外推定说明");
        }
        assumptions.setText(facts);
        if (run.upcoming.size() > 1) {
            StringBuilder future = new StringBuilder("接下来的" + run.upcoming.size() + "次提醒");
            for (int i = 0; i < run.upcoming.size(); i++) future.append('\n').append(i + 1).append("  ").append(run.upcoming.get(i));
            occurrences.setText(future); occurrences.setVisibility(View.VISIBLE);
        } else occurrences.setVisibility(View.GONE);
        copyButton.setEnabled(true); jsonButton.setEnabled(true);
    }
    private Calendar pickerReference() {
        try { return capturedReference(); }
        catch (IllegalArgumentException invalid) { return Calendar.getInstance(TimeZone.getTimeZone((String) zone.getSelectedItem())); }
    }
    private void pickDate() {
        Calendar value = pickerReference();
        new DatePickerDialog(this, (picker, year, month, day) -> {
            value.set(Calendar.DAY_OF_MONTH, 1); value.set(Calendar.YEAR, year); value.set(Calendar.MONTH, month); value.set(Calendar.DAY_OF_MONTH, day);
            reference.setText(DemoEngine.display(value));
        }, value.get(Calendar.YEAR), value.get(Calendar.MONTH), value.get(Calendar.DAY_OF_MONTH)).show();
    }
    private void pickTime() {
        Calendar value = pickerReference();
        new TimePickerDialog(this, (picker, hour, minute) -> {
            value.set(Calendar.HOUR_OF_DAY, hour); value.set(Calendar.MINUTE, minute); reference.setText(DemoEngine.display(value));
        }, value.get(Calendar.HOUR_OF_DAY), value.get(Calendar.MINUTE), true).show();
    }
    private void voice() {
        Intent recognition = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        recognition.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        recognition.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN");
        recognition.putExtra(RecognizerIntent.EXTRA_PROMPT, "说一句提醒，例如：明天下午三点开会");
        recognition.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        try { startActivityForResult(recognition, VOICE); }
        catch (ActivityNotFoundException unavailable) { Toast.makeText(this, "设备未提供语音识别服务，可直接输入或粘贴文字", Toast.LENGTH_LONG).show(); }
    }
    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != VOICE || resultCode != RESULT_OK || data == null) return;
        ArrayList<String> candidates = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (candidates == null || candidates.isEmpty()) return;
        updating = true; selectedSample = null; source.setText(candidates.get(0)); useNow.setChecked(true);
        updating = false; updateReferenceMode(); parse();
    }
    private void validateSamples() {
        batchButton.setEnabled(false);
        worker.execute(() -> {
            StringBuilder report = new StringBuilder(); int passed = 0;
            for (DemoSamples.Sample sample : DemoSamples.ALL) {
                DemoEngine.Run run = DemoEngine.parse(sample.source, DemoEngine.reference(sample.reference, ZONES[0]));
                boolean matches = sample.matches(run.parsed); if (matches) passed++;
                report.append(matches ? "✓ " : "✗ ").append(sample.name).append("\n  ")
                        .append(run.parsed.isSuccess() ? run.parsed.getNextTriggerTime() : run.parsed.getErrorCode()).append('\n');
            }
            final String title = "示例验收 " + passed + "/" + DemoSamples.ALL.size();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                batchButton.setEnabled(true); showText(title, report.toString());
            });
        });
    }
    private void showJson() {
        if (lastRun == null) return;
        DemoEngine.Run run = lastRun;
        try {
            JSONObject data = new JSONObject();
            data.put("source", run.source); data.put("reference", run.reference); data.put("timezone", run.zone);
            data.put("success", run.parsed.isSuccess()); data.put("code", run.parsed.getErrorCode().name()); data.put("message", run.parsed.getMessage());
            data.put("next_time", run.parsed.getNextTriggerTime() == null ? JSONObject.NULL : run.parsed.getNextTriggerTime());
            data.put("event_time", run.parsed.getEventTime() == null ? JSONObject.NULL : run.parsed.getEventTime());
            data.put("reference_epoch_millis", run.parsed.getReferenceEpochMillis());
            data.put("task", run.parsed.getTask() == null ? JSONObject.NULL : new JSONObject(new com.google.gson.Gson().toJson(run.parsed.getTask())));
            data.put("subject", run.subject); data.put("next_occurrences", new JSONArray(run.upcoming));
            data.put("error_start", run.parsed.getErrorStart()); data.put("error_end", run.parsed.getErrorEnd());
            JSONArray facts = new JSONArray();
            for (AlarmParseResult.Assumption fact : run.parsed.getAssumptions()) facts.put(fact.name());
            data.put("assumptions", facts); showText("结构化结果快照", data.toString(2));
        } catch (JSONException invalid) { Toast.makeText(this, "结果转换失败", Toast.LENGTH_SHORT).show(); }
    }
    private void showText(String title, String text) {
        TextView content = new TextView(this); content.setText(text); content.setTextSize(14); content.setTextIsSelectable(true); content.setPadding(dp(20), dp(12), dp(20), dp(12));
        ScrollView scroll = new ScrollView(this); scroll.addView(content);
        new AlertDialog.Builder(this).setTitle(title).setView(scroll).setPositiveButton("关闭", null)
                .setNeutralButton("复制", (dialog, which) -> copy(text)).show();
    }
    private void copy(String text) {
        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("时间解析结果", text));
        Toast.makeText(this, "已复制", Toast.LENGTH_SHORT).show();
    }
    private int dp(int value) { return (int) (getResources().getDisplayMetrics().density * value + 0.5f); }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("source", source.getText().toString()); state.putString("reference", reference.getText().toString());
        state.putBoolean("now", useNow.isChecked()); state.putInt("zone", zone.getSelectedItemPosition());
        state.putInt("sample", selectedSample == null ? -1 : DemoSamples.ALL.indexOf(selectedSample));
        super.onSaveInstanceState(state);
    }
    @Override protected void onDestroy() { generation++; worker.shutdownNow(); super.onDestroy(); }
}
