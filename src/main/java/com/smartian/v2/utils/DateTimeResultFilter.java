package com.smartian.v2.utils;

import com.smartian.v2.utils.TextSupport;

import com.smartian.v2.Constants;
import com.smartian.v2.OpLog;
import com.smartian.v2.TextPattern;
import com.smartian.v2.model.DateTimeNode;
import com.smartian.v2.model.ScheduleTaskBean;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Created by tianweitong on 2020/4/1.
 */

public class DateTimeResultFilter {

    /**
     * 获取最接近的时间段
     * @param scheduleTask
     * @return
     */
    public static String getClosestDateTime(ScheduleTaskBean task, Calendar reference) {
        try (ParserTime.Scope ignored = ParserTime.at(reference)) {
            return getClosestDateTime(task);
        }
    }

    public static String getClosestDateTime(ScheduleTaskBean scheduleTask) {

        if(scheduleTask==null ) return null;
        if (scheduleTask.getReminderRelation() != null) {
            com.smartian.v2.model.ReminderRelation relation = scheduleTask.getReminderRelation();
            if (relation.event == null || relation.event == scheduleTask) return null;
            Calendar reference = ParserTime.now();
            String event = getClosestDateTime(relation.event, relation.eventCutoff(reference));
            if (event == null) return null;
            try {
                Calendar eventTime = (Calendar) reference.clone();
                eventTime.setTime(ParserTime.format("yyyy-MM-dd HH:mm").parse(event));
                return ParserTime.format("yyyy-MM-dd HH:mm").format(relation.reminderTime(eventTime).getTime());
            } catch (java.text.ParseException | IllegalArgumentException invalid) { return null; }
        }
        String dateTime = scheduleTask.getDateTime();
        String dateformat = scheduleTask.getDateTimeFormat();
        int repeatType = scheduleTask.getRepeatType();
        if (dateTime == null || dateformat == null) {
            ParseDiagnostics.rejectIfAbsent(com.smartian.v2.AlarmParseResult.ErrorCode.INVALID_TIME); return null;
        }

        if (scheduleTask.getAnnualDateRule() != null) {
            try {
                String time = dateTime.substring(dateTime.lastIndexOf(' ') + 1);
                Calendar next = scheduleTask.getAnnualDateRule().next(ParserTime.now(), time,
                        scheduleTask.getFraquent(), repeatType == TextPattern.REPEAT_YEARLY);
                return ParserTime.format("yyyy-MM-dd HH:mm").format(next.getTime());
            } catch (IllegalArgumentException invalid) { ParseDiagnostics.reject(invalid); return null; }
        }
        try {
            Calendar reference = ParserTime.now();
            Calendar result;
            if (repeatType == TextPattern.REPEAT_NONE) {
                java.text.ParsePosition position = new java.text.ParsePosition(0);
                Date parsed = ParserTime.format(dateformat).parse(dateTime, position);
                if (parsed == null || position.getIndex() != dateTime.length()) return null;
                result = (Calendar) reference.clone();
                result.setTime(parsed);
                reference.set(Calendar.SECOND, 0);
                reference.set(Calendar.MILLISECOND, 0);
                if (result.before(reference)) { ParseDiagnostics.reject(com.smartian.v2.AlarmParseResult.ErrorCode.PAST_TIME); return null; }
            } else {
                com.smartian.v2.model.CalendarRecurrence rule = scheduleTask.getCalendarRecurrence();
                if (rule == null) {
                    rule = com.smartian.v2.model.CalendarRecurrence.from(scheduleTask, reference);
                    scheduleTask.setCalendarRecurrence(rule);
                }
                result = rule.next(reference);
            }
            return ParserTime.format("yyyy-MM-dd HH:mm").format(result.getTime());
        } catch (IllegalArgumentException invalid) { ParseDiagnostics.reject(invalid); return null; }
        catch (NullPointerException invalid) { return null; }
    }

    public static boolean isWorkDay(Calendar calendar) {

//        if(HolidayApiService.isAvailable()){
//            return HolidayApiService.checkIsWorkDay(calendar.get(Calendar.YEAR),calendar.get(Calendar.MONTH)+1,calendar.get(Calendar.DAY_OF_MONTH));
//        }
        return calendar.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY
                && calendar.get(Calendar.DAY_OF_WEEK) != Calendar.SATURDAY;
    }


    public static int getScheduleTaskRepeatType(ScheduleTaskBean scheduleTask) {
        if(scheduleTask==null) return -1;
        int fraquent = scheduleTask.getFraquent();
        if (scheduleTask.getRepeatType() != TextPattern.REPEAT_NONE && fraquent < 1) return -1;
        switch (scheduleTask.getRepeatType()){
            case TextPattern.REPEAT_EVERY_DAY:
                return fraquent == 1 ? Constants.REPEAT_EVERY_DAY : Constants.REPEAT_CUSTOM;
            case TextPattern.REPEAT_EVERY_WORK_DAY:
                return fraquent == 1 ? Constants.REPEAT_EVERY_WORKING_DAY : Constants.REPEAT_CUSTOM;
            case TextPattern.REPEAT_WEELY:

                if(fraquent==1){
                    return Constants.REPEAT_WEEKLY;
                }else if(fraquent==2){
                    return Constants.REPEAT_EVERY_TWO_WEEKS;
                }
                break;
            case TextPattern.REPEAT_MONTHLY:
                if(fraquent==1){
                    return Constants.REPEAT_PER_MONTH;
                }else if(fraquent==3){
                    return Constants.REPEAT_EVERY_THREE_MONTHS;
                }else if(fraquent==6){
                    return Constants.REPEAT_EVERY_SIX_MONTHS;
                }

                break;
            case TextPattern.REPEAT_YEARLY:
                if(fraquent==1) {
                    return Constants.REPEAT_PER_YEAR;
                }
                break;
            case TextPattern.REPEAT_NONE:
                return Constants.REPEAT_NONE;
            default:
                return -1;
        }
        return Constants.REPEAT_CUSTOM;
    }

    public static String findSubject(String source, ScheduleTaskBean scheduleTask) {
        if (scheduleTask != null && !TextSupport.isEmpty(scheduleTask.getSubjectText())) {
            return scheduleTask.getSubjectText();
        }
        if(TextSupport.isEmpty(source)){
            return "有一个定时任务";
        }

        String subjectTitle = findSubjectTitleAsCategory(source);
        if(!TextSupport.isEmpty(subjectTitle)){
            return subjectTitle;
        }
        subjectTitle = parseSubjectTitleWithDateTimeNodes(source, scheduleTask, subjectTitle);

        if(TextSupport.isEmpty(subjectTitle)){
            subjectTitle =  "有一个定时任务";
        }
        return subjectTitle;

    }

    private static String parseSubjectTitleWithDateTimeNodes(String sourceText, ScheduleTaskBean scheduleTask, String subjectTitle) {
        if(scheduleTask!=null && !TextSupport.isEmpty(sourceText)) {

            String repeatText = scheduleTask.getRepeatText();
            List<DateTimeNode> dateTimeNodes = scheduleTask.getDateTimeNodes();

            String titleText  = sourceText;
            if(!TextSupport.isEmpty(repeatText)){
                titleText = titleText.replaceAll(repeatText,"");
            }

            if(dateTimeNodes!=null) {

                for (int j = 0; j < dateTimeNodes.size(); j++) {
                    DateTimeNode dateTimeNode = dateTimeNodes.get(j);
                    if (dateTimeNode == null) continue;
                    String text = dateTimeNode.text;
                    String locatorText = dateTimeNode.locatorText;

                    if (!TextSupport.isEmpty(text)) {
                        titleText = titleText.replaceAll(text, "");
                    }
                    if (!TextSupport.isEmpty(locatorText)) {
                        titleText = titleText.replaceAll(locatorText, "");
                    }
                }
            }
            String[] stringParts = titleText.split("[，。,. ？? 、]");
            for (int i = 0; i < stringParts.length; i++) {
                String  partString = stringParts[i];
                if (!TextSupport.isEmpty(partString)) {
                    subjectTitle = partString;
                    break;
                }
            }
        }

        if(TextSupport.isEmpty(subjectTitle)){
            subjectTitle = sourceText;
        }
        if(!TextSupport.isEmpty(subjectTitle)){
            subjectTitle = subjectTitle.replaceAll(WordConstant.REMINDER_ME,"").replaceAll(WordConstant.REMEBER,"");
        }
        if (TextSupport.isEmpty(subjectTitle)){
            subjectTitle = sourceText;
            subjectTitle = subjectTitle.replaceAll(WordConstant.REMINDER_ME,"").replaceAll(WordConstant.REMEBER,"");
        }

        if(TextSupport.equals(WordConstant.REMINDER_KEYWORD,subjectTitle)){
            subjectTitle = "";
        }

        return subjectTitle;
    }

    private static String findSubjectTitleAsCategory(String sourceText) {
        if(TextSupport.isEmpty(sourceText)) return sourceText;
        for(int i = 0; i< WordConstant.TITLE_CATEGORIES.length; i++){
            String category = WordConstant.TITLE_CATEGORIES[i];
            if(sourceText.contains(category)){
                category = category.replaceAll(WordConstant.REMINDER_ME,"").replaceAll(WordConstant.REMEBER,"");
                return category;
            }
        }

        for (int i = 0; i< WordConstant.TITLE_PATTERNS_COMPLEX_ME_2.length; i++){
            Matcher matcher = Pattern.compile(WordConstant.TITLE_PATTERNS_COMPLEX_ME_2[i]).matcher(sourceText);
            if(matcher.find()){
                String group = matcher.group();
                if(group.length()>5){
                    return group.substring(5);
                }
            }
        }

        for (int i = 0; i< WordConstant.TITLE_PATTERNS_COMPLEX_ME_1.length; i++){
            Matcher matcher = Pattern.compile(WordConstant.TITLE_PATTERNS_COMPLEX_ME_1[i]).matcher(sourceText);
            if(matcher.find()){
                String group = matcher.group();
                if(group.length()>2){
                    String title = group.substring(2);
                    if(!WordConstant.REMINDER_ME.equals(title)){
                        return title;
                    }
                }
            }
        }

        for (int i = 0; i< WordConstant.TITLE_PATTERNS_ME.length; i++){
            Matcher matcher = Pattern.compile(WordConstant.TITLE_PATTERNS_ME[i]).matcher(sourceText);
            if(matcher.find()){
                String group = matcher.group();
                if(group.length()>3){
                    String title = group.substring(3);
                    if(!WordConstant.REMEBER.equals(title)){
                        return title;
                    }
                }
            }
        }

        for (int i = 0; i< WordConstant.TITLE_PATTERNS.length; i++){
            Matcher matcher = Pattern.compile(WordConstant.TITLE_PATTERNS[i]).matcher(sourceText);
            if(matcher.find()){
                String group = matcher.group();
                group = group.replaceAll(WordConstant.REMINDER_ME,"").replaceAll(WordConstant.REMEBER,"");
                return group;
            }
        }
        return null;
    }
}
