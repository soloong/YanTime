# YanTime 解析规则与实现说明

[返回 README](../README.md)

## 节气与未来闹钟

- 内置香港天文台 1901—2100 年二十四节气日期，支持简体、繁体名称，以及“清明节”“冬至节”等带“节”的写法。运行时不联网，也不依赖经验公式。
- 未指定年份时，选择下一次可触发的完整时间：先计算节日日期与前后偏移，再组合时刻，最后比较是否已经过去。例如“清明前三天上午九点”。偏移目前支持紧跟名称的“前/后 N 天”，范围不超过 366 天。
- 指定“今年”“明年”“2027年”等年份时保留指定年份；一次性提醒已过则返回 `null`。未写具体时刻时沿用解析时的当前时分。整个库保持分钟精度，当前分钟可触发。
- “每年清明”“每两年春节”保留历法规则与起始年份，逐年计算，不能仅保存换算后的公历月日。一次性闹钟确定触发年份后不再自动滚动。
- 农历节日直接换算，避免逐日扫描；母亲节按五月第二个星期日、父亲节按六月第三个星期日计算。“小年”沿用北方腊月二十三约定，地区差异仍需业务自行扩展。
- 修复工作日判断反向、分钟误用小时值、相对时间“一刻”、按日历加月、匹配索引、节点比较，以及“清明晚上”误识别成“明晚”等问题。相对小时/分钟时间保留完整日期，支持跨日和超过 24 小时。

原来的 `AsrTextHandler.handle(source)` 继续可用，并增加了传入基准时间的重载。也可以在没有 Android UI 的环境使用核心入口：

```java
Calendar reference = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"));
ScheduleTaskBean task = AlarmParser.parse("每年清明上午九点提醒我扫墓", reference);
if (task != null) {
    String next = DateTimeResultFilter.getClosestDateTime(task, reference);
    // 保存整个 task，包括 dateTimeNodes 中的 annualRule。
    // 后续重新求下次触发时间时，再传入新的 reference。
}
```

`reference` 同时指定基准时刻和闹钟时区。节气表采用香港天文台发布的当地公历日期（中国现代常用日期口径），不会按设备时区重新推算交节日期；不提供精确交节时刻。节气数据范围外、非法时间及已过期的一次性提醒返回 `null`。底层工厂和历法工具仍可抛出 `IllegalArgumentException`。

年度重复的节气/节日任务，`dateTimeFormat` 返回 `yyyy-MM-dd HH:mm`，`dateTime` 是已解析的完整候选时间；请使用 `getClosestDateTime` 和保存的规则继续计算，不要在业务端将其简化成固定月日。旧任务若仅保存了月日，无法恢复原来的节气或农历含义，需要用原始文本重新解析。

## 公历日期与重复周期

- 普通公历日期支持中文数字，例如“六月一日”，并在组合时刻后推定年份。当天时刻已过且未指定年份时选下一年；明确指定“今年”“本月”等日期且已过时返回 `null`。支持“下个月1日”“下下个月1日”的跨年计算。
- 非法日期（如四月三十一日、平年二月二十九日）直接失败，不会悄悄归一化或退化成今天的提醒。未指定年份的二月二十九日寻找下一个闰年，公历计算不受节气表 2100 年上限限制。
- “每月31号”“每年2月29日”按照已确认的策略跳过不存在的日期，不改成月底。“每两个月31号”也只在原定间隔月份中寻找，不会因跳过无效月份而改变周期。
- 普通日、周、月、年重复保存 `calendarRecurrence`，节气和节日重复保存 `annualRule`。周期以解析时所在的日/周/月份/年份为基准，明确指定星期几时以首次到达该星期的日期为基准；当天时刻已过则前进一个完整周期。后续计算及持久化均需保留完整 `ScheduleTaskBean`，避免每次以查询当天重新起算。
- 旧版重复类型常量不能表示所有周期，新增 `Constants.REPEAT_CUSTOM`（值为 9）。例如“每隔两天”“每两个月”返回该类型，实际间隔与规则在 `ScheduleTaskBean` 中；已有标准周期的常量值不变。业务收到该类型后应调用 `getClosestDateTime` 求下一次时间。
- 工作日目前指周一至周五，不含法定节假日和调休数据。旧任务未保存起算基准时，只能在首次调用 `getClosestDateTime` 时建立基准；需要恢复历史周期时应迁移保存的规则数据。

## 分句和时间关系

`AlarmParser`、`TextParserFactory` 和原来的 `AsrTextHandler` 入口现在先在分句内配对日期、时刻，再处理明确的提醒、提前量和纠正关系，仍沿用原来的规则提取与拦截器。常见的无标点语音输入也可识别。

| 输入（基准时间为 2026-12-03 10:30，另有日期的例子以当年三月初为基准） | 解析方式 |
| --- | --- |
| 明天下午三点开会，提前半小时提醒我 | 事件时间 12 月 4 日 15:00，闹钟 14:30 |
| 周六晚上聚餐，下午五点提醒我买菜 | 继承周六的日期，使用提醒分句中的 17:00 |
| 3月25日上午开会，24日下午五点提醒我准备 | 从事件继承月份，闹钟设在 3 月 24 日 17:00 |
| 明天九点，不对，改成十点提醒我 | 保留“明天”，用最后一次明确修正的 10:00 |
| 明天下午三点开会下午两点提醒我 | 无标点时按时间片段与提醒动词分开，闹钟为 14:00 |

支持“改成、改为、换成、不对、而是”后的明确时间修正；只修正时段时保留原来的钟点。普通内容里的“提前准备”“把名字改成张三”不会被当成时间指令。

提前量支持天、小时、分钟、刻，以及“半小时”“一个半小时”“一小时半”“一小时三十分钟”等表达，范围为 0—366 天，保持分钟精度。天按日历日减，小时和分钟按时长减。明确指定的事件日期所对应的提醒已过则失败；未指定日期或年份的输入仍向未来推定。

`ScheduleTaskBean.reminderRelation` 保存事件的完整任务及提前量，年度节气、农历、普通重复周期仍按事件规则逐次计算，再减去提前量。持久化时继续保存整个任务。`eventDateTime` 提供首次解析时的事件时间快照，`dateTime`/`getClosestDateTime` 提供闹钟时间；重复任务后续以规则计算结果为准。主题提取优先使用提醒分句中的内容，缺省时继承事件内容，例如“开会”“准备”。

当前接口只返回一个闹钟：一句话里两个独立提醒、没有事件依据的“提前半小时”、没有替换时间的纠正，以及在已有明确事件时刻后又同时给出提前量与独立提醒钟点（如“明天15点开会，提前一天上午9点提醒我”），均返回 `null`。更复杂的并列、范围、否定和省略表达尚未作为通用自然语言理解支持。

## 失败原因与推定说明

原来的 `AlarmParser.parse`、`AsrTextHandler.handle` 仍然返回任务/结果或 `null`。新增 `AlarmParser.parseDetailed`，同一次解析即可获得结构化结果，不会为解释结果而重新解析文本：

```java
Calendar reference = Calendar.getInstance(TimeZone.getTimeZone("Asia/Shanghai"));
AlarmParseResult result = AlarmParser.parseDetailed("今年清明上午九点提醒我", reference);
if (result.isSuccess()) {
    ScheduleTaskBean task = result.getTask();
    String next = result.getNextTriggerTime();
    for (AlarmParseResult.Assumption fact : result.getAssumptions()) {
        String explanation = fact.getDescription();
    }
} else {
    AlarmParseResult.ErrorCode code = result.getErrorCode();
    String explanation = result.getMessage();
}
```

`getErrorCode()` 可区分时间已过、日期或时刻非法、节气数据越界、重复间隔无效、无有效未来周期、多个独立提醒、缺少事件时间、缺少月份上下文、缺少纠正内容、不支持的提前量等情况。成功时错误码为 `NONE`；失败时任务和下一次时间均为 `null`，不附带未采用候选的推定信息。尚未细分的失败使用 `UNSUPPORTED_EXPRESSION`，不会猜测具体原因。

成功结果的 `getAssumptions()` 按实际采用的结果报告：推定年份或日期、沿用基准时分、时段默认时刻、继承前文、采用纠正、减去提前量、重复周期起算基准。这些是规则执行的事实，不是置信度评分。显式日期、时刻不会被标记为默认值；只在探索事件上下文时使用的默认时刻，也不会误报为最终闹钟的默认时刻。

详细结果还包含基准时间戳、时区、首次解析的事件时间，以及可定位错误的原文范围。`getErrorStart()` / `getErrorEnd()` 是 Java 字符串的 UTF-16 索引，结束位置不包含在范围内；无法准确定位时均为 `-1`。结果中的时间、说明是此次解析的快照，说明列表不可修改；后续重复提醒继续使用保存的完整任务规则计算。

同时修复了重复间隔与年份混淆的问题，例如“每四年2月29日”不再把“四年”当成 2004 年；若解析时的周期起点使该规则始终落在平年，返回 `NO_FUTURE_OCCURRENCE`。周、月、年重复中的非法钟点也统一拒绝，避免先归一化再误报成功。

## 中文数字与性能

中文数字转换改为按字符扫描，避免按“十、百、千、万”的单位大小枚举替换组合。现有 `DateTimeHelper.replaceChineseNumberToArbirc` 方法名与调用方式保留。

- 支持数字串年份“二〇二七”、零占位“一百零五”“一万零三”、十百千万组合，以及“两、俩、仨”等数字写法。
- 按已确认的口语规则，“一百二”为120，“一万三”为13000；“一百零二”“一万零三”仍为102、10003。无法明确解释的“一千二三”等返回 `AMBIGUOUS_NUMBER`。
- 时长、提前量和重复间隔共用数字转换。负数、暂不支持的小数时长和数值溢出返回 `INVALID_NUMBER`，避免截取数字后半段错误创建闹钟；完整钟点、分钟超出范围返回 `INVALID_TIME`。
- 相对日期/时长的正则预编译并复用，去掉每次创建的单位映射、重复数字替换和重复扫描；刻钟换算直接按匹配到的数量计算。
- “半小时后”“半分钟后”使用整数毫秒计算，修复浮点时间戳丢失精度造成的分钟偏差。保持现有分钟精度输出。

本机混合样例的独立JVM基准（Java 11.0.28、macOS、固定256 MB堆；单位为每条样例的中位耗时）：

| 项目 | 本轮修改前 | 本轮修改后 |
| --- | ---: | ---: |
| 中文数字转换（含千、万和零占位） | 176.2 微秒 | 0.27 微秒 |
| 整句闹钟解析 | 68.5 微秒 | 63.4 微秒 |

原始记录在 `benchmarks/local-jvm-2026-12-03.txt`，样例和测量方法在 `src/benchmark/java/com/smartian/v2/ParserBenchmark.java`。微基准受JIT、GC和系统负载影响，这些数值用于本地比较，不代表Android真机时延，也不意味着整句解析获得与数字转换相同的加速比例。可复跑：

```sh
bash scripts/benchmark-jvm.sh
```

## 测试与数据维护

JDK 8 及以上可直接运行核心回归检查，不需要 Android SDK、网络或模拟 Android 实现：

```sh
bash scripts/test-jvm.sh
```

Android 构建使用 Gradle 6.x、JDK 8/11 与 Android SDK 28：

```sh
gradle assembleDebug testDebugUnitTest
```

数据来源：[香港天文台公历与农历对照表](https://www.hko.gov.hk/tc/gts/time/conversion.htm)，整理日期为 2026-12-03。原始文本地址为 `https://www.hko.gov.hk/tc/gts/time/calendar/text/files/T{year}c.txt`；1909、1914、1974、2029、2030 年使用同站的 `calendar/pdf/files/{year}.pdf`。原始来源对远期接近午夜的节气日期存在预测误差有专门说明，内置数据遵循该站发布版本。

可审阅的日期在 `data/solar-terms-hko.csv`，每年按“小寒、大寒、立春……冬至”排列。核对源站并更新 CSV 后运行以下命令；脚本会校验年份连续性、每年 24 项、日期合法性与顺序，再生成 Java 紧凑表：

```sh
python3 scripts/generate-solar-terms.py
bash scripts/test-jvm.sh
```
