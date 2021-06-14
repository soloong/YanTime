# AsrClockParser

#### 介绍
闹钟文本的“中文自然语言语意解析工具”，采用非NLP方案，纯代码解析。  
支持扩展、支持节日解析、支持自定义节日、支持重复多频次日期时间解析。  
目前的缺点：对农历 “初xx”等解析未能完全适配。

#### 测试
"这礼拜六上午12点提醒我浇花",  
"后天下午3点提醒我打篮球",  
"3月25日有会，3月24日下午提醒我做准备",  
"3月25日上午，大概9点提醒我去跑步",  
"星期六下午去参加聚会，下午5点过10分提醒我",  
"每天下午6点提醒我开日会",  
"明天下午提醒我去唱歌",  
"星期天下午15点去唱歌",  
"一百二十分钟中后提醒我去吃饭",  
"80秒之后提醒起床",  
"每月5日发工资，我要查看账户",  
"每天早上8点起床洗漱",  
"每周日下午三点去跑步",  
"国庆节日去爬山",  
"清明节提醒我",  
"春节去探亲",  
"光棍节买个手机"  

![avatar](https://gitee.com/smartian_git/AsrClockParser/blob/master/images/screenshot-20210614-102805.png)  
![avatar](https://gitee.com/smartian_git/AsrClockParser/blob/master/images/screenshot-20210614-102830.png)  
![avatar](https://gitee.com/smartian_git/AsrClockParser/blob/master/images/screenshot-20210614-103433.png)  



#### 使用

``` java
public class AsrTextHandler {
    private Context context;
    public AsrTextHandler(Context context){
        this.context = context.getApplicationContext();
    }

    public  AsrParserResult handle(String source) {
        if (TextUtils.isEmpty(source)) {
            return null;
        }
        long startTime = System.currentTimeMillis();
        AbstractTextParser parser = TextParserFactory.createParser(source);
        ScheduleTaskBean scheduleTask = parser.getScheduleTaskBean();

        Log.e("AsrReminder", "handle cost time ==>" + (System.currentTimeMillis() - startTime) + "," + source);
        if (scheduleTask == null) {
            Log.e("AsrReminder", "解析失败");
            handleAsrErrorPhase();
            return null;
        }
        String dateTime = scheduleTask.getDateTime();
        String dateformat = scheduleTask.getDateTimeFormat();

        if (shouldDisplayError(dateTime, dateformat)) {
            Log.e("AsrReminder", "无效语句");
            handleAsrErrorPhase();
            return null;
        }
        int repeatType = DateTimeResultFilter.getScheduleTaskRepeatType(scheduleTask);
        if (repeatType == -1) {
            handleAsrErrorPhase();
            return null;
        }
        String closestDateTime = DateTimeResultFilter.getClosestDateTime(scheduleTask);
        if (TextUtils.isEmpty(closestDateTime)) {
            handleAsrErrorPhase();
            Log.e("AsrReminder", "准确时间无法推定");
            return null;
        }
        AsrParserResult result = new AsrParserResult();
        String subject = DateTimeResultFilter.findSubject(scheduleTask.getSourceText(), scheduleTask);

        if (TextUtils.isEmpty(subject)) {
            handleAsrErrorPhase();
            Log.e("AsrReminder", "纯日期时间，无效解析");
            return null;
        }
        result.setResultInfo(scheduleTask);
        result.setSource(source);
        result.setSubjectName(subject);
        result.setRemark(scheduleTask.getSourceText());
        result.setRepeatType(repeatType);
        result.setRepeatTime(closestDateTime);
        OpLog.e("AsrReminder", "--habitBean>" + result);
        CharSequence subjectHtmlText = TextRenderHandler.getInstance().getResultContent(context, scheduleTask);
        result.setSubjectHtmlText(subjectHtmlText);
        return result;
    }

    private static void handleAsrErrorPhase() {
        Log.e("AsrReminder", "解析失败");
    }
    private static boolean shouldDisplayError(String dateTime, String dateformat) {
        return TextUtils.isEmpty(dateTime) || TextUtils.isEmpty(dateformat);
    }
}

```