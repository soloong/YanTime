# YanTime · 言时

**Turn a sentence into a reminder time.** A Java library for parsing Chinese time expressions in alarm and reminder applications.

[中文](README.md) | English

**Runs on Android and Java backends.** Use the AAR for Android or the standalone JAR for Java 8+ services, desktop apps and CLI tools. Both builds share the same parsing rules.

YanTime parses expressions such as “明天下午三点开会，提前半小时提醒我” (meeting tomorrow at 3 PM; remind me 30 minutes earlier) into event times, reminder times, subjects, and recurrence rules. Local rules and calendar calculations deliver **fast, offline parsing without a model or API key**. Evolved from AsrClockParser, it retains the original Java packages and compatibility entry points.

- Repository: [soloong/YanTime](https://github.com/soloong/YanTime)
- Feedback: [Issues](https://github.com/soloong/YanTime/issues)
- License: [Apache License 2.0](LICENSE)

## Downloads

| Platform | GitHub Release asset | Minimum requirements |
| --- | --- | --- |
| Java services, desktop apps, and CLI tools | [YanTime.jar](https://github.com/soloong/YanTime/releases/latest/download/YanTime.jar) | Java 8, standard library only |
| Android apps | [YanTime-release.aar](https://github.com/soloong/YanTime/releases/latest/download/YanTime-release.aar) | Android API 14, with Android compatibility adapters |

See [all releases and release notes](https://github.com/soloong/YanTime/releases).

## Contents

- [Downloads](#downloads)
- [Features](#features)
- [Screenshots](#screenshots)
- [Why YanTime](#why-yantime)
- [YanTime vs model-based approaches](#yantime-vs-model-based-approaches)
- [Parsing flow](#parsing-flow)
- [Examples](#examples)
- [Getting started](#getting-started)
  - [Java backend deployment](#java-backend-deployment)
- [Result API and errors](#result-api-and-errors)
- [Reproducible reference times](#reproducible-reference-times)
- [Recurring tasks and application scheduling](#recurring-tasks-and-application-scheduling)
- [Date and inference rules](#date-and-inference-rules)
- [Android demo](#android-demo)
- [Testing and data maintenance](#testing-and-data-maintenance)
- [Current limitations](#current-limitations)
- [Performance and evaluation](#performance-and-evaluation)
- [Repository layout](#repository-layout)
- [FAQ](#faq)
- [Contributing and license](#contributing-and-license)

## Features

- **Low latency:** direct local rule and date calculations, approximately 46.7 μs per sentence in the local warmed mixed-input benchmark.
- **Future-oriented inference:** find the next reminder for named holidays, solar terms, and unqualified weekdays. A plain month and day use the reference year, and an explicitly specified year is honored.
- **Solar terms and holidays:** built-in dates for all 24 solar terms from 1901 through 2100, lunar holidays, Mother's Day, Father's Day, and more.
- **Recurrence:** daily, weekly, monthly, yearly, and interval rules; skip nonexistent dates such as the 31st or February 29.
- **Time relationships:** separate event and reminder times; support advance offsets, inherited dates, and corrections such as “改成十点” (change to 10 o'clock).
- **Chinese numbers:** support expressions such as “二〇二七”, “两小时”, and “一百二分钟”.
- **Explainable results:** error codes, source spans, and explanations of the inferences actually used.
- **Android demo:** text input, system speech recognition, fixed reference times, recurrence previews, and structured results.

English text here documents the library; parsing English time expressions is not a supported feature.

## Screenshots

### Enter a sentence and inspect the reference time

![YanTime Demo input: a New Year's Day meeting with a 30-minute advance reminder](images/yantime-demo-input.png)

With **2026-12-26 11:46 in Asia/Shanghai** as the reference, “元旦下午三点开会，提前半小时提醒我” produces a reminder at **2027-01-01 14:30**. The omitted year is inferred as the next New Year's Day; the reminder is 30 minutes before the 15:00 event.

### Inspect the event, reminder, subject, and assumptions

![YanTime Demo result: event time, reminder time, reference, and assumptions](images/yantime-demo-result.png)

The result screen shows the next reminder, event time, subject, recurrence, reference, timezone, elapsed time, and assumptions. Results can be copied or inspected as structured data. The event shown is at **2027-02-05 15:00**, with a reminder 30 minutes earlier at **14:30**.

The input and result screens show different examples.

## Why YanTime

### Fast responses from one local call

YanTime executes rules, calendar conversions, and date calculations directly. There are no model weights to load, inference steps to run, or network round trips to wait for. Short commands become structured results quickly, making it a good fit for voice-command processing, alarm setup, and on-device reminders.

A warmed Java 11 benchmark on this machine measured approximately **46.7 μs per full sentence (0.047 ms)** and **0.23 μs per Chinese-number conversion** on the mixed short-input corpus. [Raw results and methodology](benchmarks/local-jvm-v1.0.0.txt) are included for reproduction.

### Lightweight deployment without a model service

Use the AAR on Android or the standalone JAR on Java backends, with the same parsing core. No model download, API key, inference service, or per-parse token charge is required.

Parsing is entirely offline: input text does not need to leave the device. The demo obtains speech input from the device's recognition service, then parses the text locally with YanTime.

### Built for the next eligible reminder

Recognizing a time is only the first step. An application also needs to resolve years, validate dates, reject past reminders, and calculate subsequent occurrences. YanTime handles these as part of parsing:

- Combine Qingming's date and clock time, advancing to another year when this year's occurrence has passed.
- Honor an explicit year and return an error when its reminder is already past.
- Skip months without a 31st while preserving the recurrence anchor and interval.
- Bind advance offsets to events and preserve them in recurrence rules.

### Explainable results and maintainable rules

Typed Java results include event times, reminder times, recurrence rules, error codes, and assumptions. Defaults, inherited dates, corrections, and advance offsets are traceable. Fixed input, reference, and timezone make results reproducible for acceptance checks and regression testing.

## YanTime vs model-based approaches

**For short Chinese alarm and reminder expressions, YanTime offers low latency, lightweight deployment, and explicit calendar calculations.** It produces usable times and recurrence rules without invoking a general-purpose LLM.

| Dimension | YanTime | General-purpose LLM time parsing |
| --- | --- | --- |
| Response path | Direct local rule matching and date calculation | Model inference; cloud calls also add network and service-queue latency |
| Parsing overhead | Approximately 46.7 μs per sentence in the local warmed short-input benchmark | Depends on model size, input/output length, hardware, and deployment |
| Cold start | No model weights to load | Local deployment loads weights; cloud use depends on service availability |
| Deployment | Android AAR / Java JAR, no inference runtime | Local weights and inference runtime, or a remote API |
| Offline use and privacy | Fully offline; text stays local | Local models can run offline; cloud models require requests |
| Per-call fees | No model API / token charges | Self-hosted inference resources or cloud API charges |
| Calendars | Built-in solar terms, lunar dates, validity checks, and future inference | Usually paired with calendar tools or application code to validate calculations |
| Recurring reminders | Preserved anchors, invalid-date skipping, and advance offsets | Needs an output schema and subsequent-occurrence calculation |
| Output | Typed tasks, times, rules, and error codes | Text or structured output that must map to application objects |
| Debugging and maintenance | Replay rules, inputs, and references; add regression cases | Manage model versions, prompts, tools, and output validation |
| Language scope | Focused Chinese time and reminder expressions | Better suited to open-ended language, multiple languages, and multi-turn context |

**Choosing an approach:** use YanTime directly for Chinese alarms, scheduled reminders, offline devices, and Java backend time parsing. When a product also needs open-ended conversation, let a model handle conversational understanding and YanTime handle dates, calendars, and recurrence calculations. The library works independently without a model dependency.

This comparison focuses on general-purpose LLMs. Specialized small temporal-extraction models have different deployment and performance characteristics and can be evaluated separately for your product.

## Parsing flow

```mermaid
flowchart TD
    A[Chinese input + reference + timezone] --> B[Number and time-expression rules]
    B --> C[Clauses, event/reminder relationships, corrections]
    C --> D[Gregorian / lunar / solar-term calculations]
    D --> E[Clock times, offsets, and recurrence rules]
    E --> F[Validity checks and future inference]
    F --> G[Task, reminder, error code, and assumptions]
    G --> H[Application persistence and system scheduling]
```

This is a conceptual flow; extraction and relationship processing can interleave. `AlarmParser` is the main entry point, `TextParserFactory` selects parsers, `SentenceTextParser` handles composed relationships, and `DateTimeResultFilter` calculates eligible occurrences. Calendar calculations, number normalization, and recurrence rules live in the corresponding utility and model classes.

## Examples

All examples below use **2026-12-26 10:30 in Asia/Shanghai** as the reference. Outputs change with the reference supplied to the parser.

| Input | Reminder time or behavior |
| --- | --- |
| 明天下午三点开会，提前半小时提醒我 | 2026-12-27 14:30; event at 15:00 |
| 一百二分钟后提醒我 | 2026-12-26 12:30 (120 minutes later) |
| 每月31号上午九点提醒我 | First: 2026-12-31 09:00; skip months without a 31st |
| 清明上午九点提醒我 | 2027-04-05 09:00 |
| 今年清明上午九点提醒我 | Fail with `PAST_TIME`; do not silently change the year |
| 昨天开会，提前半小时提醒我 | `PAST_TIME`. The 30-minute lead is relative to yesterday's event. |
| 12月25日下午三点开会，提前半小时提醒我 | `PAST_TIME`. December 25 falls in the reference year. |
| 圣诞节下午开会，提前半小时提醒我 | 2027-12-25 13:30, using the next Christmas Day |
| 上周开会，今天下午三点提醒我 | 2026-12-26 15:00 |
| 12月25日下午开会，现在就提醒我 | 2026-12-26 10:30 (the reference time) |
| 明天九点提醒我整理昨天开会的纪要 | 2026-12-27 09:00; yesterday remains part of the task content |
| 明天九点，不对，改成十点提醒我 | 2026-12-27 10:00 |
| 今天下午三点，啊不明天下午四点提醒我 | 2026-12-27 16:00, using the corrected time |
| 今天下午三点或者明天下午四点提醒我 | 2026-12-27 16:00, using the last time mentioned |
| 明天九点提醒我买牛奶、鸡蛋，顺便取快递 | 2026-12-27 09:00, with the full subject «买牛奶、鸡蛋，顺便取快递» |

Expressions such as 昨日, 昨天, 前天, 上周, 上月, and 去年 can describe past events. A separate valid reminder time takes precedence, such as 3 p.m. today, 9 a.m. tomorrow, or right now. If the sentence gives only a past event and a lead time relative to it, YanTime returns `PAST_TIME`. A plain month and day in a one-time reminder normally use the reference year. Named holidays, solar terms, and yearly repeats can look up their next occurrence. A yearless February 29 can still resolve to the next leap day when the reference year is not a leap year.

## Getting started

### Clone and build

```sh
git clone https://github.com/soloong/YanTime.git
cd YanTime
```

### Java backend deployment

The parser core lives in `src/main/java` and uses only the Java standard library. The Android manifest, `AsrTextHandler`, and rich text adapters live in `src/android`. JVM applications can call `AlarmParser` directly.

To build from source, run the command from the repository root. The standalone build was verified with JDK 8, JDK 11, and Gradle 6.8.3 using local tools only.

```sh
gradle -p jvm clean build --offline
```

Copy the downloaded `YanTime.jar` or the locally built `jvm/build/libs/YanTime.jar` to your service’s `libs/` directory and add the local dependency in `build.gradle`. The library is not published to Maven Central.

```groovy
dependencies {
    implementation files('libs/YanTime.jar')
}
```

To try the parser without a framework, save this example as `Reminder.java` in the repository root.

```java
import com.smartian.v2.AlarmParser;
import com.smartian.v2.AlarmParseResult;
import java.util.Calendar;
import java.util.TimeZone;

public class Reminder {
    public static void main(String[] args) {
        Calendar now = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"));
        now.clear();
        now.set(2026, Calendar.DECEMBER, 3, 10, 30);
        AlarmParseResult result = AlarmParser.parseDetailed(
                "明天下午三点开会，提前半小时提醒我", now);
        if (result.isSuccess()) {
            System.out.println(result.getNextTriggerTime()); // 2026-12-04 14:30
        } else {
            System.err.println(result.getErrorCode());
        }
    }
}
```

```sh
javac -encoding UTF-8 -cp jvm/build/libs/YanTime.jar Reminder.java
java -cp ".:jvm/build/libs/YanTime.jar" Reminder
```

On Windows, replace the classpath separator `:` with `;`. In production, remove `clear()` and `set(...)` and create a fresh calendar in the user’s time zone for each request. Your service stores the result and schedules notifications.

The Android AAR already includes the parser. Use only one artifact per app. The Android-specific `AsrTextHandler` and rich text rendering are available only in the AAR.

### Build the Android library and demo

Verified Android build environment: **JDK 11, Gradle 6.8.3, Android Gradle Plugin 4.1.2, and Android SDK 28**. Sources use Java 8 language features. Minimum Android API: 14 for the library, 21 for the demo. Install SDK Platform 28 and configure its location using `ANDROID_HOME` or a local `local.properties` file.

No Gradle Wrapper is included yet. These commands require a compatible local Gradle installation; the initial build needs dependency downloads.

```sh
gradle :assembleRelease :demo:assembleDebug
```

- Library: `build/outputs/aar/YanTime-release.aar`
- Demo: `demo/build/outputs/apk/debug/demo-debug.apk`

### Add the library to an Android app

Copy the downloaded or locally built AAR to your app module's `libs/` directory. Add these dependencies to that module's Groovy `build.gradle`, with `google()` and `mavenCentral()` configured as repositories:

```groovy
dependencies {
    implementation files('libs/YanTime-release.aar')
    implementation 'com.google.code.gson:gson:2.7'
    implementation 'com.android.support:support-annotations:28.0.0'
}
```

A local AAR does not carry Maven transitive dependency metadata, so declare the dependencies explicitly. These versions match this repository's build; align versions with any existing dependencies in your application.

### Parse a sentence

```java
import com.smartian.v2.AlarmParser;
import com.smartian.v2.AlarmParseResult;
import java.util.Calendar;
import java.util.TimeZone;

Calendar reference = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"));
AlarmParseResult result = AlarmParser.parseDetailed(
        "明天下午三点开会，提前半小时提醒我", reference);

if (result.isSuccess()) {
    String reminderTime = result.getNextTriggerTime();
    String eventTime = result.getEventTime();
    String subject = result.getTask().getSubjectText();
    // Create an alarm, notification, or calendar entry in your application.
} else {
    AlarmParseResult.ErrorCode code = result.getErrorCode();
    String message = result.getMessage();
    // Ask the user to clarify or correct the input as appropriate.
}
```

`reference` defines both the reference instant and timezone. Use an explicit fixed reference to reproduce issues; capture the current time for each real-world parse. Existing `AlarmParser.parse(...)` and Android-only `AsrTextHandler.handle(...)` entry points remain available and return `null` on parsing failure.

### Store recurrence rules and calculate the next occurrence

```java
import com.smartian.v2.model.ScheduleTaskBean;
import com.smartian.v2.utils.DateTimeResultFilter;

ScheduleTaskBean task = AlarmParser.parse("每年清明上午九点提醒我", reference);
if (task != null) {
    String next = DateTimeResultFilter.getClosestDateTime(task, reference);
    // Persist the entire task; supply a new reference for subsequent queries.
}
```

Preserve complete rules, including `annualRule`, `calendarRecurrence`, and `reminderRelation`. Storing only the first converted month/day or timestamp loses the recurrence semantics. To advance beyond an occurrence, use a reference later than that occurrence's minute.

## Result API and errors

Prefer `AlarmParser.parseDetailed(source, reference)` to obtain the task and diagnostics in one call.

| Field / method | Meaning |
| --- | --- |
| `isSuccess()` | Whether a valid reminder was produced |
| `getTask()` | Complete `ScheduleTaskBean`, including the original subject via `getSubjectText()`; `null` on failure |
| `getNextTriggerTime()` | Reminder snapshot as `yyyy-MM-dd HH:mm`; `null` on failure |
| `getEventTime()` | Event-time snapshot; may be `null` without a separate event time |
| `getErrorCode()` / `getMessage()` | Typed error and description; `NONE` on success |
| `getAssumptions()` | Read-only list of inferences actually used |
| `getReferenceEpochMillis()` / `getTimeZoneId()` | Reference timestamp and timezone |
| `getErrorStart()` / `getErrorEnd()` | UTF-16 source span, end exclusive; `-1` if unavailable |

Common errors and suggested application handling:

| Error code | Meaning / handling |
| --- | --- |
| `EMPTY_INPUT` / `NO_TIME` | Ask for input or a usable time expression |
| `INVALID_REFERENCE` | Check integration for a missing reference argument |
| `INVALID_DATE` / `INVALID_TIME` | Ask the user to correct an invalid date or clock time |
| `INVALID_NUMBER` / `AMBIGUOUS_NUMBER` | Ask for a valid, unambiguous number |
| `PAST_TIME` | The explicit reminder is past; ask whether to change its date |
| `REMINDER_NOT_REQUESTED` | The user declined or requested cancellation. Skip creating an alarm. |
| `CALENDAR_OUT_OF_RANGE` | Explain the supported calendar range |
| `INVALID_REPEAT` / `NO_FUTURE_OCCURRENCE` | Invalid rule or no valid future date under its recurrence anchor |
| `MULTIPLE_REMINDERS` | Split independent reminders into separate parses |
| `MISSING_EVENT` / `MISSING_DATE_CONTEXT` | An advance reminder lacks an event, or an omitted date lacks context |
| `MISSING_CORRECTION` / `AMBIGUOUS_TIME` | Ask for the replacement time or clarify the relationship |
| `UNSUPPORTED_OFFSET` / `UNSUPPORTED_EXPRESSION` | Offset limits exceeded or expression not yet covered |

Do not turn every failure into a time today or send invalid input to the scheduler. For time-sensitive applications, a generic unsupported-expression error is preferable to inventing a date.

```java
for (AlarmParseResult.Assumption assumption : result.getAssumptions()) {
    String description = assumption.getDescription();
    // Display the inference actually used, such as inherited date context.
}
```

## Reproducible reference times

“Tomorrow”, “this year”, and “next month” are relative to the reference. Treat the reference as an API input rather than an implicit test environment:

```java
Calendar fixed = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"));
fixed.clear();
fixed.set(2026, Calendar.DECEMBER, 26, 10, 30);
AlarmParseResult replay = AlarmParser.parseDetailed(
        "明天下午三点开会，提前半小时提醒我", fixed);
// Reminder: 2026-12-27 14:30; event: 2026-12-27 15:00.
```

`Calendar` uses zero-based months; constants avoid off-by-one mistakes. Output strings do not contain a timezone. Keep the parsing timezone when storing results or converting them into scheduling timestamps; do not reinterpret them using another default timezone.

## Recurring tasks and application scheduling

1. Parse, check success, and obtain the complete task.
2. Persist its rules, anchor, source text, and timezone information. Manage stable task IDs and trigger history separately in the application.
3. Call `DateTimeResultFilter.getClosestDateTime(task, reference)` for the next eligible reminder.
4. Convert the result using the same timezone and schedule it through the appropriate alarm, notification, or job mechanism.
5. After triggering, query again with a reference later than that reminder's minute. Do not implement recurrence by repeatedly adding a fixed number of days to the first timestamp.

Annual solar terms can change Gregorian dates, and lunar holidays cannot be fixed to a Gregorian month/day. “Every two months on the 31st” requires both an interval and a skip policy. Nonstandard intervals may use `Constants.REPEAT_CUSTOM`; do not reconstruct their semantics from legacy repeat-type constants alone.

The demo's JSON is a display/debugging snapshot, not a permanently stable external storage protocol. Version application persistence and regression-test saved tasks when rules or data change. Old tasks storing only the first month/day cannot recover their original solar-term or lunar intent automatically.

## Date and inference rules

| Situation | Behavior |
| --- | --- |
| Solar term or holiday without an explicit year | Combine date, offsets, and time, then choose the next eligible occurrence |
| Explicit year with a reminder already in the past | Fail; preserve the specified year |
| No clock time or time-of-day period | Reuse the reference hour and minute |
| Only a period such as morning or evening | Apply that period's default time policy; reported in the assumptions |
| Monthly 31st or annual February 29 | Skip nonexistent dates and retain the original recurrence anchor |
| Working days | Monday through Friday; no statutory holiday or make-up workday calendar |
| 一百二 / 一万三 | Interpret as 120 / 13000; 一百零二 remains 102 |

Outputs have **minute precision**, and the current minute is eligible. Validate scheduling, timezone changes, and daylight-saving behavior on the devices your application targets.

## Android demo

Open the repository in Android Studio and run the `demo` module, or install the built APK:

```sh
adb install -r demo/build/outputs/apk/debug/demo-debug.apk
adb shell am start -n com.smartian.asrclock.demo/.MainActivity
```

The app is named **YanTime Demo**. Its application ID remains `com.smartian.asrclock.demo` to support updates over existing installations.

The demo defaults to the current time at parsing. Selecting a built-in example switches to that example's fixed reference. The actual reference time and timezone appear below the parse button. Inspect event and reminder times, subjects, assumptions, errors, up to five future occurrences, and a JSON snapshot.

The demo displays parsing results; it **does not schedule system alarms or notifications**. Voice input uses the recognition service available on the device; the parser itself runs offline.

## Testing and data maintenance

```sh
# Core JVM regression: JDK 8+, no Android SDK or network required
bash scripts/test-jvm.sh

# Android library and demo unit tests
gradle testDebugUnitTest :demo:testDebugUnitTest

# Device smoke test: installs APKs and interacts with the demo
bash scripts/test-demo-device.sh

# Local performance benchmark
bash scripts/benchmark-jvm.sh
```

Device tests require USB debugging and `adb`. Set `ANDROID_SERIAL` when multiple devices are connected. UI smoke tests include programmatic button callbacks and do not replace physical or mirrored touch testing.

Solar-term dates come from the [Hong Kong Observatory's Gregorian–Lunar Calendar Conversion Tables](https://www.hko.gov.hk/tc/gts/time/conversion.htm). They represent local civil dates (UTC+08:00), not exact astronomical crossing instants, and are not recalculated for the device timezone. Future dates follow the source's published data.

Reviewable data is in [data/solar-terms-hko.csv](data/solar-terms-hko.csv). After verifying the source and editing the CSV, regenerate the compact Java table and run the regression suite:

```sh
python3 scripts/generate-solar-terms.py
bash scripts/test-jvm.sh
```

## Current limitations

- One parse returns one alarm. Multiple independent reminders fail with `MULTIPLE_REMINDERS`.
- Rule-based parsing does not fully cover complex coordination, ranges, negation, or ellipsis. Unrecognized expressions may return `UNSUPPORTED_EXPRESSION`.
- Solar-term data covers 1901–2100. Lunar data covers lunar years 1900–2099, subject to valid conversion boundaries. Ordinary Gregorian dates are not limited by the solar-term table's upper year.
- Solar-term day offsets support “前/后 N 天” immediately after the name, up to 366 days. Advance reminders support days, hours, minutes, quarter-hours, and related expressions, subject to minute precision and the same 366-day bound.
- “小年” follows the northern Chinese convention of the 23rd day of the twelfth lunar month. Regional conventions can be extended through existing interceptors.
- Error spans use Java UTF-16 indices with an exclusive end; `-1` means no precise span is available. Assumptions describe executed rules, not confidence scores.

See [parsing semantics and implementation notes](docs/parser-semantics.md) for more details on compatibility, rule persistence, and performance. These additional notes are currently in Chinese.

## Performance and evaluation

### Measured locally: approximately 47 μs per warmed short sentence

These results were produced by running `bash scripts/benchmark-jvm.sh` against the v1.0.0 release code. [Raw measurement record](benchmarks/local-jvm-v1.0.0.txt).

| Measurement | Per-case time, median of 9 rounds |
| --- | ---: |
| Chinese number conversion | 0.23 μs |
| Full alarm parsing | 46.7 μs (0.047 ms) |

Environment: Java 11.0.28, macOS, a 256 MB heap. Each corpus contains six cases, with four warm-up rounds and nine measured rounds, each repeated 80 times. Each round's total time is averaged per case before taking the median across nine rounds. Inputs cover ordinary times, solar terms, monthly 31st rules, intervals, advance reminders, and corrections.

The measurement covers the warmed JVM parser, excluding speech recognition, Android UI, system scheduling, and model inference. The Android timings in the screenshots use a different platform and measurement setup. Measure application latency on the target device and inputs.

Historical optimization results are in the [2026-12-03 benchmark](benchmarks/local-jvm-2026-12-03.txt), with implementation details in the [parsing and performance notes](docs/parser-semantics.md).

### Regression coverage

The v1.0.0 JAR passed 39,174 regression checks on Java 8, covering dates, recurrence, corrections, subject preservation, and past events. Android library and Demo unit tests passed, including validation of all 16 built-in Demo examples. Calendar and boundary coverage includes programmatic checks; device UI smoke tests and touch acceptance are separate.

## Repository layout

```text
YanTime/
├── src/main/java/com/smartian/v2/  Shared Java parser
│   ├── AlarmParser.java          Structured parsing entry point
│   ├── SentenceTextParser.java   Clauses and time relationships
│   ├── model/                    Tasks, recurrence, and advance-reminder rules
│   ├── filters/                  Interceptors and extension points
│   └── utils/                    Dates, calendars, numbers, and result calculation
├── src/android/                  Android manifest, adapters, and rich text rendering
├── jvm/                          Standalone Java JAR build
├── src/test/                     Core regression and Gradle test adapter
├── src/benchmark/                Local JVM benchmark
├── demo/                         Android app and UI tests
├── data/solar-terms-hko.csv       Reviewable solar-term dates
├── scripts/                      Tests, benchmarks, and data generation
├── images/                       README screenshots
├── docs/                         Detailed parsing semantics
├── LICENSE                       Full Apache-2.0 license
└── NOTICE                        Attribution and source information
```

### Extending the parser

Start a new case with explicit input, reference, timezone, and expected behavior. Locate the appropriate number, date, relationship, or recurrence layer. Existing `IDateTimeNodeInterceptor` and `TextParserInterceptorManager` provide date-rule extension points; review their implementation and test effects on other rules before integrating an extension.

For semantic changes, cover invalid dates, past times, year boundaries, repeated recurrence queries, and ordinary text that should not become a time instruction, as well as successful cases. Update solar-term CSV data first, then regenerate Java data rather than editing the compact table directly.

## FAQ

**Is this speech recognition?** No. The parser takes Chinese text from typing or recognition. The demo invokes the device's existing speech service.

**Can I use it on a server?** Yes. Add the standalone JAR to a Java 8+ service and call `AlarmParser.parseDetailed` in your request handler. See [Java backend deployment](#java-backend-deployment).

**Does it parse English?** It currently targets Chinese time expressions. An English README does not imply English parsing support.

**Why can Qingming change Gregorian dates?** Solar terms use year-specific dates rather than fixed month/day values. The output is a civil date, not an exact astronomical instant.

**Why does a demo example not use today?** Built-in examples select fixed reference times for reproducibility. Enable current-time mode, parse again, and inspect the displayed reference and timezone.

**Does an omitted time default to 9 AM?** Without a clock time or period, it reuses the reference hour/minute. A specified period uses its period-specific default, reported in the assumptions.

**Is every input guaranteed correct?** No. Evaluate on application-specific inputs and clarify unsupported or ambiguous requests with users. Both rules and models need application validation before scheduling real alarms.

**Can I use it commercially?** Project code is provided under Apache-2.0. Follow the [full license](LICENSE) when using or distributing it and retain applicable third-party notices. The project license does not replace terms for third-party data or dependencies.

## Contributing and license

Report unexpected results through [Issues](https://github.com/soloong/YanTime/issues). Include the original input, reference date and time, timezone, expected result, and actual result. Changes to parsing rules should include a reproducible regression case.

The original author has relicensed YanTime under the [Apache License 2.0](LICENSE). See [NOTICE](NOTICE) for attribution and provenance. Third-party dependencies and calendar resources remain subject to their own applicable licenses or terms; this project license does not replace those terms. Thanks to the original project contributors and the Hong Kong Observatory for its calendar resources.
