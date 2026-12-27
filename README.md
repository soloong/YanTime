# YanTime · 言时

**一句话，定个时间。** 面向闹钟与提醒场景的 Java 中文时间语义解析库。

中文 | [English](README.en.md)

**支持 Android 和 Java 后台部署。** Android 应用使用 AAR，Java 8+ 服务、桌面应用和命令行工具使用独立 JAR。两端共用同一套解析规则。

YanTime 将“明天下午三点开会，提前半小时提醒我”解析为事件时间、提醒时间、主题与重复规则。采用本地规则与历法计算，**离线运行、响应快、无需模型或 API Key**。项目由 AsrClockParser 演进而来，保留原有 Java 包名与兼容入口。

- 仓库：[soloong/YanTime](https://github.com/soloong/YanTime)
- 反馈：[Issues](https://github.com/soloong/YanTime/issues)
- 许可：[Apache License 2.0](LICENSE)

## 下载

| 平台 | GitHub Release 产物 | 最低要求 |
| --- | --- | --- |
| Java 服务端、桌面与命令行 | [YanTime.jar](https://github.com/soloong/YanTime/releases/latest/download/YanTime.jar) | Java 8，只依赖 Java 标准库 |
| Android 应用 | [YanTime-release.aar](https://github.com/soloong/YanTime/releases/latest/download/YanTime-release.aar) | Android API 14，包含 Android 兼容入口 |

查看[全部版本和发布说明](https://github.com/soloong/YanTime/releases)。

## 目录

- [下载](#下载)
- [能做什么](#能做什么)
- [界面预览](#界面预览)
- [为什么选择 YanTime](#为什么选择-yantime)
- [YanTime vs 模型方案](#yantime-vs-模型方案)
- [解析流程](#解析流程)
- [解析示例](#解析示例)
- [快速开始](#快速开始)
  - [Java 后台部署](#java-后台部署)
- [结果 API 与错误处理](#结果-api-与错误处理)
- [可复现的基准时间](#可复现的基准时间)
- [重复任务与业务调度](#重复任务与业务调度)
- [日期与推定约定](#日期与推定约定)
- [运行 Demo](#运行-demo)
- [测试与维护](#测试与维护)
- [当前边界](#当前边界)
- [性能与验收口径](#性能与验收口径)
- [项目结构](#项目结构)
- [常见问题](#常见问题)
- [贡献与许可](#贡献与许可)

## 能做什么

- **低延迟**：直接在本地完成规则与日期计算，本机预热混合短句基准约46.7 μs/条。
- **面向未来的时间推定**：节日、节气和未限定的星期可寻找下一次提醒；普通月日默认使用基准年份，明确指定的年份不会被替换。
- **节气与节日**：内置 1901—2100 年二十四节气日期，支持农历节日、母亲节、父亲节等。
- **重复提醒**：支持日、周、月、年及间隔周期；每月31日、每年2月29日跳过不存在的日期。
- **时间关系**：区分事件与提醒，支持提前量、前文日期继承及“改成十点”等纠正表达。
- **中文数字**：支持“二〇二七”“两小时”“一百二分钟”等表达。
- **可解释的结果**：返回失败原因、原文错误范围和实际采用的推定说明。
- **Android Demo**：文字输入、系统语音输入、固定基准复现、重复提醒预览和结构化结果查看。

## 界面预览

### 输入一句话，查看本次解析基准

![YanTime Demo 输入页：元旦下午三点开会，提前半小时提醒](images/yantime-demo-input.png)

图中以 **2026-12-26 11:46，Asia/Shanghai** 为基准，将“元旦下午三点开会，提前半小时提醒我”推定为 **2027-01-01 14:30** 提醒。未指定年份时，跨年寻找下一次元旦；提醒时刻由事件时刻15:00减去30分钟得到。

### 查看事件、提醒、主题与推定说明

![YanTime Demo 结果页：事件时间、提醒时间、基准与推定说明](images/yantime-demo-result.png)

结果页展示下次提醒、事件时间、主题、周期、基准、时区、耗时与推定说明，支持复制和查看结构化结果。图中事件发生在 **2027-02-05 15:00**，提前半小时后的提醒为 **14:30**。

输入页与结果页分别展示不同示例。

## 为什么选择 YanTime

### 响应快：一次本地调用，直接得到时间

YanTime 直接执行规则匹配、历法转换和日期计算，没有模型权重加载、推理或网络往返。短句输入可以快速得到结构化结果，适合语音指令处理、闹钟设置和端侧提醒等交互场景。

本机 Java 11 预热基准中，混合短句的整句解析约 **46.7 μs/条（0.047 ms）**，中文数字转换约 **0.23 μs/条**。[原始记录与测量方法](benchmarks/local-jvm-v1.0.0.txt)可直接复跑。

### 部署轻：一个库，无需模型服务

Android 使用 AAR，Java 后台使用独立 JAR，两端共用解析核心。无需下载模型、配置 API Key、部署推理服务或为每次解析支付 token 费用。

解析全程离线，输入文本无需离开本机。Demo 的语音输入由设备语音服务提供，文本解析由 YanTime 在本地完成。

### 为“下一次提醒”设计

识别时间之后，还需要确定年份、检查日期是否合法、判断提醒是否已经过去，以及计算后续重复周期。YanTime 一次解析就完成这些工作：

- “清明”先组合日期与时刻；今年已过时选择下一年。
- “今年清明”保留用户指定年份；提醒已过就返回明确错误。
- “每月31号”跳过没有31日的月份；间隔周期保持原有起算点。
- “提前半小时”绑定事件时间，并将提前量保留在重复规则中。

### 结果可解释，规则可维护

返回类型化 Java 对象，包含事件时间、提醒时间、重复规则、错误码和推定说明。默认时刻、日期继承、纠正和提前量均可追踪；固定输入、基准与时区即可复现结果，便于产品验收和版本回归。

## YanTime vs 模型方案

**对于中文闹钟和提醒这样的短句时间解析，YanTime 的优势是低延迟、轻量部署和确定的日历计算。** 无需启动一次大模型推理，就能得到业务可直接使用的时间与重复规则。

| 维度 | YanTime | 通用大模型时间解析 |
| --- | --- | --- |
| 响应路径 | 本地规则匹配与日期计算，直接返回结果 | 需要模型推理；云端调用还包含网络往返与服务排队 |
| 解析开销 | 本机预热短句基准约46.7 μs/条 | 随模型规模、输入输出长度、硬件与部署方式变化 |
| 冷启动 | 无模型权重需要加载 | 本地部署需要加载模型，云端依赖服务就绪 |
| 部署 | Android AAR / Java JAR，无推理运行时 | 本地权重与推理运行时，或远程 API 服务 |
| 离线与隐私 | 完全离线，文本留在本机 | 本地模型可以离线；云端需要发送请求 |
| 调用费用 | 无模型 API / token 费用 | 自部署推理资源或云端调用费用 |
| 历法能力 | 内置节气、农历、日期合法性与未来推定 | 通常需要结合历法工具或业务代码校验计算结果 |
| 重复提醒 | 保存周期起点、跳过无效日期、保留提前量 | 需要设计输出结构，并实现后续周期计算 |
| 输出 | 类型化任务、时间、规则和错误码 | 文本或结构化输出，需要映射到业务对象 |
| 排错与维护 | 规则、输入与基准可回放，增加用例即可回归 | 需同时管理模型版本、提示词、工具与输出校验 |
| 语言范围 | 专注中文时间与提醒表达 | 更适合开放表达、多语言和多轮上下文 |

**选型建议：** 中文闹钟、日程提醒、离线设备、Java 后台时间解析，可以直接使用 YanTime。若产品还需要开放式多轮对话，让模型负责对话理解，YanTime 负责日期、历法和重复规则计算；当前库无需模型依赖即可独立使用。

这里以通用大模型方案为主要对比对象。专用小型时间抽取模型的部署和性能特征不同，可按产品需要另行选型。

## 解析流程

```mermaid
flowchart TD
    A[中文输入 + 基准时间 + 时区] --> B[数字与时间表达规则]
    B --> C[分句、事件与提醒关系、纠正]
    C --> D[公历 / 农历 / 节气日期计算]
    D --> E[组合时刻、偏移与重复规则]
    E --> F[有效性检查与未来时间推定]
    F --> G[任务、提醒时间、错误码与推定说明]
    G --> H[业务层持久化与系统调度]
```

这是概念流程，具体提取与关系处理会交错执行。主要入口为 `AlarmParser`，`TextParserFactory` 选择相应解析器，`SentenceTextParser` 处理组合关系，`DateTimeResultFilter` 计算可触发时间。历法计算、数字归一化和重复规则分别保存在对应工具与模型类中。

## 解析示例

下表统一以 **2026-12-26 10:30，Asia/Shanghai** 为基准。日期随传入的基准改变，并非固定输出。

| 输入 | 提醒时间或行为 |
| --- | --- |
| 明天下午三点开会，提前半小时提醒我 | 2026-12-27 14:30；事件为15:00 |
| 一百二分钟后提醒我 | 2026-12-26 12:30 |
| 每月31号上午九点提醒我 | 首次为2026-12-31 09:00；跳过没有31日的月份 |
| 清明上午九点提醒我 | 2027-04-05 09:00 |
| 今年清明上午九点提醒我 | 失败：`PAST_TIME`，不会擅自改成明年 |
| 昨天开会，提前半小时提醒我 | `PAST_TIME`，提前量以昨天的事件为基准 |
| 12月25日下午三点开会，提前半小时提醒我 | `PAST_TIME`，月日指基准年份的 12 月 25 日 |
| 圣诞节下午开会，提前半小时提醒我 | 2027-12-25 13:30，取下次圣诞节 |
| 上周开会，今天下午三点提醒我 | 2026-12-26 15:00 |
| 12月25日下午开会，现在就提醒我 | 2026-12-26 10:30（基准时刻） |
| 明天九点提醒我整理昨天开会的纪要 | 2026-12-27 09:00；“昨天”保留为任务内容 |
| 明天九点，不对，改成十点提醒我 | 2026-12-27 10:00 |
| 今天下午三点，啊不明天下午四点提醒我 | 2026-12-27 16:00，采用改口后的时间 |
| 今天下午三点或者明天下午四点提醒我 | 2026-12-27 16:00，采用后说出的时间 |
| 明天九点提醒我买牛奶、鸡蛋，顺便取快递 | 2026-12-27 09:00，事项为「买牛奶、鸡蛋，顺便取快递」 |

「昨日」「昨天」「前天」「上周」「上月」「去年」可以描述过去的事件。句子另给出有效的提醒时间时，以提醒时间为准，例如「今天下午三点」「明天九点」「现在就提醒我」。只有过去的事件和相对于该事件的提前量时，返回 `PAST_TIME`。一次性提醒里的普通月日默认指基准年份；节气、节日和年度重复可以查找下次出现的日期。没有写年份的 2 月 29 日在平年仍可找到下一个有效闰日。

## 快速开始

### 获取与构建

```sh
git clone https://github.com/soloong/YanTime.git
cd YanTime
```

### Java 后台部署

解析核心在 `src/main/java`，只使用 Java 标准库。Android 的 Manifest、`AsrTextHandler` 和富文本适配都在 `src/android`。JVM 应用直接调用 `AlarmParser`。

如果需要从源码构建，在仓库根目录运行以下命令。独立构建已用 JDK 8、JDK 11 和 Gradle 6.8.3 验证，只使用本地 Gradle 和 JDK。

```sh
gradle -p jvm clean build --offline
```

将下载的 `YanTime.jar` 或源码构建出的 `jvm/build/libs/YanTime.jar` 复制到后台项目的 `libs/`，在应用的 `build.gradle` 中添加本地依赖。仓库尚未发布到 Maven Central。

```groovy
dependencies {
    implementation files('libs/YanTime.jar')
}
```

也可以在仓库根目录将下面的示例保存为 `Reminder.java`，直接验证后台解析。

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

Windows 下把类路径分隔符 `:` 换成 `;`。示例固定了时间，线上请去掉 `clear()` 和 `set(...)`，每次请求按用户所在时区创建当前时间。后台服务负责保存结果并调度通知。

Android AAR 已包含解析核心，请勿同时引入 JAR。Android 专用的 `AsrTextHandler` 和富文本渲染仅随 AAR 提供。

### 构建 Android 库和 Demo

已验证的 Android 构建环境：**JDK 11、Gradle 6.8.3、Android Gradle Plugin 4.1.2、Android SDK 28**。项目使用 Java 8 语言级别，库最低 Android API 14，Demo 最低 API 21。请安装 Android SDK Platform 28，并通过 `ANDROID_HOME` 或本机 `local.properties` 配置 SDK 路径。

仓库目前没有 Gradle Wrapper，以下命令使用本机安装的兼容 Gradle；首次构建需要下载依赖。

```sh
gradle :assembleRelease :demo:assembleDebug
```

- 库：`build/outputs/aar/YanTime-release.aar`
- Demo：`demo/build/outputs/apk/debug/demo-debug.apk`

### 在 Android 应用中接入

将下载或构建出的 AAR 复制到应用模块的 `libs/`，在该模块的 Groovy `build.gradle` 中添加依赖，并配置 `google()`、`mavenCentral()` 仓库：

```groovy
dependencies {
    implementation files('libs/YanTime-release.aar')
    implementation 'com.google.code.gson:gson:2.7'
    implementation 'com.android.support:support-annotations:28.0.0'
}
```

本地 AAR 不附带 Maven 的传递依赖元数据，因此需要声明上述依赖；版本与当前仓库构建一致。已有相应依赖时统一管理版本。

### 解析一句话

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
    // 由业务层创建系统闹钟、通知或日程。
} else {
    AlarmParseResult.ErrorCode code = result.getErrorCode();
    String message = result.getMessage();
    // 按错误原因提示用户补充或修改输入。
}
```

`reference` 同时确定基准时刻与时区。复现问题时请显式传入固定基准；正式使用时在每次解析时获取当前时间。兼容入口 `AlarmParser.parse(...)` 和 Android 端的 `AsrTextHandler.handle(...)` 仍可使用，解析失败时返回 `null`。

### 保存重复规则并计算下一次

```java
import com.smartian.v2.model.ScheduleTaskBean;
import com.smartian.v2.utils.DateTimeResultFilter;

ScheduleTaskBean task = AlarmParser.parse("每年清明上午九点提醒我", reference);
if (task != null) {
    String next = DateTimeResultFilter.getClosestDateTime(task, reference);
    // 持久化整个 task；后续传入新的基准，继续计算下一次。
}
```

请保留 `annualRule`、`calendarRecurrence`、`reminderRelation` 等完整规则，不要只保存首次换算后的月日或时间字符串。计算再下一次时，基准应晚于上次触发的那一分钟，避免重复得到同一次结果。

## 结果 API 与错误处理

优先使用 `AlarmParser.parseDetailed(source, reference)`，一次调用同时获取任务和诊断信息。

| 字段 / 方法 | 含义 |
| --- | --- |
| `isSuccess()` | 本次是否得到有效提醒 |
| `getTask()` | 完整 `ScheduleTaskBean`，用 `getSubjectText()` 获取事项原文；失败时为 `null` |
| `getNextTriggerTime()` | 此次求得的提醒时间，格式为 `yyyy-MM-dd HH:mm`；失败时为 `null` |
| `getEventTime()` | 事件时间快照；没有单独事件时间时可能为 `null` |
| `getErrorCode()` / `getMessage()` | 类型化错误与说明；成功时错误码为 `NONE` |
| `getAssumptions()` | 实际采用的推定说明，只读列表 |
| `getReferenceEpochMillis()` / `getTimeZoneId()` | 本次基准时间戳与时区 |
| `getErrorStart()` / `getErrorEnd()` | 错误原文范围，UTF-16索引，左闭右开；无法定位时为 `-1` |

常见错误及建议处理方式：

| 错误码 | 含义 / 业务处理建议 |
| --- | --- |
| `EMPTY_INPUT` / `NO_TIME` | 缺少输入或可用时间，提示补充 |
| `INVALID_REFERENCE` | 调用方未提供有效基准参数，检查集成 |
| `INVALID_DATE` / `INVALID_TIME` | 日期或钟点非法，提示修改输入 |
| `INVALID_NUMBER` / `AMBIGUOUS_NUMBER` | 数字无效或有歧义，请使用完整表达 |
| `PAST_TIME` | 明确指定的提醒已过，询问是否更改日期 |
| `REMINDER_NOT_REQUESTED` | 识别到「别提醒」「不用提醒」或取消指令，跳过创建闹钟 |
| `CALENDAR_OUT_OF_RANGE` | 超出历法数据范围，提示可支持的范围 |
| `INVALID_REPEAT` / `NO_FUTURE_OCCURRENCE` | 重复规则无效或在该周期起点下没有有效未来时间 |
| `MULTIPLE_REMINDERS` | 多个独立提醒，请拆成多次解析 |
| `MISSING_EVENT` / `MISSING_DATE_CONTEXT` | 提前提醒缺少事件或省略日期缺少上下文 |
| `MISSING_CORRECTION` / `AMBIGUOUS_TIME` | 纠正内容缺失或时间关系不明确，请澄清 |
| `UNSUPPORTED_OFFSET` / `UNSUPPORTED_EXPRESSION` | 超出提前量能力或尚未覆盖的表达 |

不要把任何失败都自动降级为“今天某个时间”，也不要让错误输入继续进入系统调度。对尚未细分的表达返回通用错误，比猜一个日期更适合要求明确时间的业务。

```java
for (AlarmParseResult.Assumption assumption : result.getAssumptions()) {
    String description = assumption.getDescription();
    // 展示“从前文继承了时间信息”等本次实际采用的说明。
}
```

## 可复现的基准时间

“明天”“今年”“下个月”都相对于基准解释。请把基准视为接口输入，而不是隐含的测试环境：

```java
Calendar fixed = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"));
fixed.clear();
fixed.set(2026, Calendar.DECEMBER, 26, 10, 30);
AlarmParseResult replay = AlarmParser.parseDetailed(
        "明天下午三点开会，提前半小时提醒我", fixed);
// 提醒：2026-12-27 14:30；事件：2026-12-27 15:00。
```

`Calendar` 的月份从0开始，上例使用常量避免偏差。返回的时间字符串本身不携带时区；保存或转换为调度时间戳时，必须同时使用此次解析的时区，不能用另一个默认时区重新解释。

## 重复任务与业务调度

1. 解析并检查成功状态，获取完整任务。
2. 保存任务对象中的规则、起算基准、原始文本与时区信息；业务另行管理稳定的任务 ID 和触发记录。
3. 用 `DateTimeResultFilter.getClosestDateTime(task, reference)` 求当前应触发的下一次提醒。
4. 将结果按相同时区转换为业务调度所需的时间，调用系统闹钟、通知或任务队列。
5. 触发后用晚于该次提醒分钟的新基准重新求值；重复提醒不要仅对首次时间戳加固定天数。

年度节气可能改变公历日期，农历节日也不能固定为某月某日；“每两个月31号”需要同时保留周期和无效日期跳过策略。新型间隔周期可能使用 `Constants.REPEAT_CUSTOM`，不要只根据旧版重复类型常量重建规则。

Demo 的 JSON 是展示与调试快照，不是承诺永久兼容的外部存储协议。产品接入时应给持久化格式加业务版本，升级规则或数据后运行历史任务回归；旧任务若只保存首次月日，无法凭空恢复原来的节气或农历语义。

## 日期与推定约定

| 情况 | 处理方式 |
| --- | --- |
| 未指定年份的节气或节日 | 先组合日期、偏移与时刻，再选择下一次可触发时间 |
| 明确指定年份，提醒已经过去 | 失败，保留用户指定年份 |
| 没说几点，也没指定时段 | 沿用基准时间的小时和分钟 |
| 只说“上午”“晚上”等时段 | 使用该时段的默认时刻策略；可从推定说明查看 |
| 每月31日、每年2月29日 | 跳过不存在的日期，保持原有周期起点 |
| 工作日 | 周一至周五，不包含法定节假日或调休数据 |
| 一百二、一万三 | 按口语理解为120、13000；一百零二仍为102 |

结果保持**分钟精度**，当前分钟允许触发。系统调度、时区变化及夏令时场景需要业务结合目标设备验证。

## 运行 Demo

Android Studio 打开仓库，选择 `demo` 模块运行，或安装构建产物：

```sh
adb install -r demo/build/outputs/apk/debug/demo-debug.apk
adb shell am start -n com.smartian.asrclock.demo/.MainActivity
```

应用名称为 **YanTime Demo**，应用 ID 保留为 `com.smartian.asrclock.demo`，便于覆盖升级。

默认使用点击解析时的当前时间；点击内置示例会切换到示例的固定基准。按钮下方显示实际使用的基准时间和时区。可查看事件与提醒时间、主题、推定说明、失败原因、最多5次重复提醒及 JSON 快照。

Demo 展示解析结果，**不会创建系统闹钟或通知**。“语音输入”调用设备提供的识别服务；解析器本身离线运行。

## 测试与维护

```sh
# 核心 JVM 回归：JDK 8+，无需 Android SDK 或联网
bash scripts/test-jvm.sh

# Android 库与 Demo 的单元测试
gradle testDebugUnitTest :demo:testDebugUnitTest

# 真机界面烟雾测试：会安装 APK 并操作 Demo
bash scripts/test-demo-device.sh

# 本地性能基准
bash scripts/benchmark-jvm.sh
```

真机测试需开启 USB 调试并安装 `adb`；多设备时用 `ANDROID_SERIAL` 选择目标。界面烟雾测试包含程序触发按钮回调，不能替代实际手指或投屏触摸验收。

节气日期来源为[香港天文台公历与农历对照表](https://www.hko.gov.hk/tc/gts/time/conversion.htm)，内置表记录的是当地公历日期（UTC+08:00），不提供精确交节时刻，也不会按设备时区重新推算交节日期。远期日期遵循源站发布版本。

可审阅数据位于 [data/solar-terms-hko.csv](data/solar-terms-hko.csv)。核对源站并修改 CSV 后，重新生成紧凑表并运行回归：

```sh
python3 scripts/generate-solar-terms.py
bash scripts/test-jvm.sh
```

## 当前边界

- 一次解析只返回一个闹钟；多个独立提醒返回 `MULTIPLE_REMINDERS`。
- 采用规则解析，复杂的并列、范围、否定和省略表达未全面支持；不能理解的输入可能返回 `UNSUPPORTED_EXPRESSION`。
- 节气日期支持1901—2100年；农历数据覆盖农历1900—2099年，具体转换还受有效日期边界限制。普通公历不受节气表的2100年上限限制。
- 节气前后日期偏移支持紧跟名称的“前/后 N 天”，范围不超过366天；提前提醒支持天、小时、分钟和刻等表达，同样受分钟精度与366天范围限制。
- “小年”采用北方腊月二十三约定；地区习惯可通过现有拦截器扩展。
- 错误位置为 Java 字符串 UTF-16 索引，结束位置不包含在范围内；无法精确定位时为 `-1`。推定说明是规则执行事实，不是置信度。

更多兼容性、规则持久化和性能说明见[解析规则与实现说明](docs/parser-semantics.md)。

## 性能与验收口径

### 本机实测：预热短句解析约47 μs/条

以下结果在 v1.0.0 发布代码上运行 `bash scripts/benchmark-jvm.sh` 得到：[原始记录](benchmarks/local-jvm-v1.0.0.txt)。

| 测量项 | 每样例耗时（9轮结果中位数） |
| --- | ---: |
| 中文数字转换 | 0.23 μs |
| 整句闹钟解析 | 46.7 μs（0.047 ms） |

环境为 Java 11.0.28、macOS、256 MB堆。每组6个样例，4轮预热、9轮测量，每轮运行80遍；先将每轮总耗时平均到单样例，再取9轮中位数。语料包括普通时间、节气、每月31日、间隔周期、提前提醒与纠正表达。

测量范围为预热后的 JVM 解析核心，不包含语音识别、Android UI、系统调度或模型推理。截图中的 Android 耗时与此基准的运行平台和测量条件不同；具体产品延迟以目标设备和输入为准。

历史优化前后记录见[2026-12-03基准](benchmarks/local-jvm-2026-12-03.txt)，实现说明见[解析规则与性能](docs/parser-semantics.md)。

### 回归覆盖

v1.0.0 的 JVM JAR 在 Java 8 上通过 39,174 项回归检查，覆盖日期、重复周期、改口、事项保留和过去事件。Android 库与 Demo 单元测试通过，Demo 同时验收了 16 个内置样例。历法和边界条件包含程序化检查；真机 UI 烟雾测试与触摸验收另行进行。

## 项目结构

```text
YanTime/
├── src/main/java/com/smartian/v2/  共享 Java 解析核心
│   ├── AlarmParser.java          结构化解析入口
│   ├── SentenceTextParser.java   分句与时间关系
│   ├── model/                    任务、重复与提前提醒规则
│   ├── filters/                  拦截器与扩展点
│   └── utils/                    日期、历法、数字与结果计算
├── src/android/                  Android Manifest、兼容入口与富文本渲染
├── jvm/                          独立 Java JAR 构建
├── src/test/                     核心回归与 Gradle 测试适配
├── src/benchmark/                本地 JVM 基准
├── demo/                         Android 演示与界面测试
├── data/solar-terms-hko.csv       可审阅的节气日期
├── scripts/                      测试、基准与数据生成
├── images/                       README 截图
├── docs/                         详细解析规则
├── LICENSE                       Apache-2.0 全文
└── NOTICE                        署名与资料来源
```

### 扩展与贡献建议

新增场景先固定输入、基准、时区与预期，再定位数字处理、日期计算、关系解析或周期计算的对应层。现有 `IDateTimeNodeInterceptor` 和 `TextParserInterceptorManager` 可用于接入特定日期规则；扩展前应阅读实现并验证对其他规则的影响。

修改语义规则时，除成功路径外也应验证非法日期、过去时间、跨年、重复任务多次求值以及原先不应被识别的普通文本。节气更新优先修改 CSV，再用生成脚本更新 Java 数据，不要直接改紧凑表。

## 常见问题

**这是语音识别库吗？** 不是。输入是识别或键入后的中文文本。Demo 只负责调用设备已有的语音识别服务。

**能直接在服务端使用吗？** 可以。将独立 JAR 引入 Java 8+ 服务，在请求处理中调用 `AlarmParser.parseDetailed`。详见[Java 后台部署](#java-后台部署)。

**能识别英文吗？** 当前面向中文时间表达。英文 README 是使用说明，不代表具备英文解析能力。

**为什么“清明”每年日期不一样？** 节气使用逐年日期表，而非固定公历月日；返回的是当天日期，不是精确交节时刻。

**为什么示例解析不像“今天”？** 内置示例使用固定基准复现预期；切换“使用当前时间”后再解析，并核对按钮下方显示的基准与时区。

**没有说几点会默认9点吗？** 没有钟点也没有时段时沿用基准时分；仅指定时段时使用时段默认策略，结果中会给出说明。

**能保证任意输入都准确吗？** 不能。请以实际业务语料验证，遇到不支持或歧义时向用户澄清。模型或规则都应在创建真实闹钟前接受业务校验。

**能商用吗？** 项目代码按 Apache-2.0 提供，使用和分发时按[许可证全文](LICENSE)履行相应要求，并保留适用的第三方声明。项目许可不会替代第三方数据或依赖的条款。

## 贡献与许可

欢迎通过 [Issues](https://github.com/soloong/YanTime/issues) 提交无法解析或结果不符合预期的句子。请附上输入原文、基准日期和时分、时区、期望结果与实际结果；修复解析规则时请一并提供可复现的回归用例。

项目由原作者统一采用 [Apache License 2.0](LICENSE)，署名与来源说明见 [NOTICE](NOTICE)。第三方依赖及历法资料仍遵循各自适用的许可或使用条款；本项目的许可证不替代这些条款。感谢原项目贡献者及香港天文台提供的历法资料。
