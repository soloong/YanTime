# YanTime · 言时

**Turn a sentence into a reminder time.** A Java library for parsing Chinese time expressions in alarm and reminder applications.

[中文](README.md) | English

**Runs on Android and Java backends.** Use the AAR for Android or the standalone JAR for Java 8+ services, desktop apps and CLI tools. Both builds share the same parsing rules.

YanTime parses expressions such as “明天下午三点开会，提前半小时提醒我” (meeting tomorrow at 3 PM; remind me 30 minutes earlier) into event times, reminder times, subjects, and recurrence rules. It uses rules, runs offline, and requires no model or API key. Evolved from AsrClockParser, it retains the original Java packages and compatibility entry points.

- Repository: [soloong/YanTime](https://github.com/soloong/YanTime)
- Feedback: [Issues](https://github.com/soloong/YanTime/issues)
- License: [Apache License 2.0](LICENSE)

## Contents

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

- **Future-oriented inference:** find the next eligible occurrence when a year or date is omitted; honor explicitly specified years.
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

The result screen shows the next reminder, event time, subject, recurrence, reference, timezone, elapsed time, and assumptions. Results can be copied or inspected as structured data. These screenshots come from different interactions and are not a paired input/output example. They retain the demo's earlier branding; the project is now YanTime. The displayed elapsed time is one device observation, not a general performance guarantee.

## Why YanTime

### Built for the next eligible reminder

Extracting a date is only part of creating a reminder. The application must also resolve the year, invalid dates, past times, and recurrence anchors. YanTime includes these policies in parsing:

- For an unspecified-year Qingming reminder, calculate the date and clock time together, then advance to another year if the complete reminder has passed.
- Preserve an explicitly requested year. A past “今年清明” fails instead of silently becoming next year.
- Skip months without a 31st while retaining the recurrence anchor and interval.
- Bind an advance offset to the event and preserve that relationship for future occurrences.

### Local execution and straightforward deployment

Parsing does not call a remote model, download weights, require an API key, or depend on an inference service. It returns structured results locally, without model-service per-request or token charges. Device computation and integration and maintenance still have costs.

The parser itself does not upload input. Application logs, analytics SDKs, cloud backups, and the demo's system speech-recognition service have their own data-handling behavior.

### Inspectable rules and reproducible issues

With the same version, input, reference, timezone, and runtime configuration, rule execution is straightforward to reproduce and regression-test. Failures distinguish invalid dates, past times, multiple reminders, and missing context. Successful results report defaults, inherited context, corrections, and advance offsets actually used.

Rules can still contain bugs and coverage gaps. YanTime provides an inspectable path to diagnosing and fixing behavior; it does not promise to understand every Chinese sentence.

## YanTime vs model-based approaches

“Models” include both specialized temporal extraction models and general-purpose LLMs, which have different capabilities, footprints, and deployment costs. This is an engineering comparison, not a benchmark against a particular model.

| Dimension | YanTime | Model-based approach |
| --- | --- | --- |
| Execution | Local Java rules, calendar data, and date calculations | Local inference or a cloud API, depending on deployment |
| Dependencies | Android AAR or standalone Java JAR, no weights or inference service | May require weights, a runtime, or API credentials |
| Offline use and privacy | Parsing stays offline and text can remain on the device | Local models can also run offline; cloud use needs clear data-handling arrangements |
| Reproducibility | Fixed rules and references facilitate replay and diagnosis | Depends on model version, inference settings, and backend; some systems support fixed or constrained output |
| Language coverage | Implemented Chinese time and reminder rules | With suitable training coverage, better suited to open-ended wording and complex context |
| Calendars and recurrence | Explicit solar-term, lunar, anchor, and offset rules | Can extract intent; production systems still benefit from calendar and scheduling code for calculation and validation |
| Output structure | Typed Java results, error codes, and rule objects | Labels, structured output, or JSON are possible; business semantics still require validation |
| Explanations | Reports rules and defaults actually used | A natural-language explanation need not match the computation; verify the underlying fields |
| Extension | Rules, interceptors, data updates, and regression cases | Training, fine-tuning, prompts, retrieval, or tool use, depending on the system |
| Cost sources | Local computation, integration, and rule maintenance | Inference, service calls, deployment, and model maintenance, depending on the system |
| Performance and accuracy | Measure on target inputs and devices | Measure using the same corpus, hardware, and acceptance criteria |

**Start with YanTime for:** Chinese alarms, offline reminders, on-device interaction, bounded business vocabularies, and applications that must explain date inference and preserve recurrence rules over time.

**Consider a model for:** multi-turn conversation, cross-sentence people/event relationships, open-domain wording, multilingual understanding, and intentions outside the implemented rules. A specialized extraction model may also be lightweight; compare against your actual corpus.

**Hybrid designs are possible, but no model fallback is built in:** parse with rules first. For genuinely missing language understanding, use a model to propose intent or ask the user for clarification, then validate with explicit date, calendar, and recurrence calculations. Handle definite failures such as `PAST_TIME` and `INVALID_DATE` according to application policy rather than rewriting every failure into success. Do not schedule an unchecked model output directly.

No shared-corpus YanTime/model evaluation is included, so this project makes no claim of superior accuracy or a particular speedup over models.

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
| 明天九点，不对，改成十点提醒我 | 2026-12-27 10:00 |

## Getting started

### Clone and build

```sh
git clone https://github.com/soloong/YanTime.git
cd YanTime
```

### Java backend deployment

From the repository root, use a local JDK and Gradle installation (tested with JDK 11 and Gradle 6.8.3). The standalone build requires no Android SDK, Gson or network access.

```sh
gradle -p jvm clean build --offline
```

Copy `jvm/build/libs/YanTime.jar` to your service’s `libs/` directory and add the local dependency in `build.gradle`. The library is not published to Maven Central.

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

Copy the generated AAR to your app module's `libs/` directory. Add these dependencies to that module's Groovy `build.gradle`, with `google()` and `mavenCentral()` configured as repositories:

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
| `getTask()` | Complete `ScheduleTaskBean`; `null` on failure |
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

The repository retains [raw local JVM benchmark results](benchmarks/local-jvm-2026-12-03.txt): Java 11.0.28, macOS, a 256 MB heap, four warm-up rounds and nine measured rounds, comparing rule optimizations on a small mixed corpus.

| Measurement | Before | After |
| --- | ---: | ---: |
| Chinese number conversion, median time per case | 176.2 μs | 0.27 μs |
| Full alarm parsing, median time per case | 68.5 μs | 63.4 μs |

These are local microbenchmarks, not Android end-to-end latency measurements. They exclude speech recognition, networking, and system scheduling, and are not model comparisons. JIT, GC, cold starts, hardware, input length, and rule paths affect results. The number-conversion speedup does not represent the full-parser speedup.

The core regression script currently reports 38,601 checks. Demo JVM coverage includes eight test methods and validation of 12 built-in examples. Check counts are not counts of independent natural-language sentences or accuracy scores. Device UI smoke tests and real touch testing are separate activities.

To compare rules and models, use the same corpus and evaluate event time, reminder time, timezone, recurrence, failure types, repeated recurrence queries, warm/cold latency, memory, and deployment cost. Build a separate test set representative of your application and distinguish unsupported inputs from incorrect acceptance.

## Repository layout

```text
YanTime/
├── src/main/java/com/smartian/v2/  Shared Java parser
│   ├── AlarmParser.java          Structured parsing entry point
│   ├── SentenceTextParser.java   Clauses and time relationships
│   ├── model/                    Tasks, recurrence, and advance-reminder rules
│   ├── filters/                  Interceptors and extension points
│   └── utils/                    Dates, calendars, numbers, and result calculation
├── src/android/java/             Android adapters and rich text rendering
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
