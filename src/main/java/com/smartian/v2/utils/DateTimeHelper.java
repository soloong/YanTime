package com.smartian.v2.utils;

import com.smartian.v2.utils.TextSupport;


import com.smartian.v2.TextPattern;
import com.smartian.v2.model.DateTimeNode;

import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Created by tianweitong on 2020/3/15.
 */

public class DateTimeHelper  implements TextPattern {

    public static DateTimeNode findBestDateNode(List<DateTimeNode> dateTimeNodes, int Type) {
        if(dateTimeNodes==null || dateTimeNodes.size()==0) return null;
        Collections.sort(dateTimeNodes);
        for (int i=dateTimeNodes.size()-1;i>=0;i--){
            DateTimeNode dateTimeNode = dateTimeNodes.get(i);
            if(dateTimeNode.type==Type){
                return dateTimeNode;
            }

        }
        return null;
    }


    public static int getNext31DayMonth(int month) {
        int[] months = {1, 3, 5, 7, 8, 10, 12};
        int nextMonth = -1;
        for (int i = 0; i < months.length; i++) {
            if (months[i] > month) {
                nextMonth = months[i];
                break;
            }
        }
        if (month == 12) {
            nextMonth = 1;
        }
        return nextMonth;
    }

    public static boolean isLeapYear(int year) {
        boolean isLeapYear = (year % 4 == 0);
        isLeapYear = isLeapYear && (year % 100 != 0);
        isLeapYear = isLeapYear || (year % 400 == 0);
        return isLeapYear;
    }


    public static boolean has31Day(int month) {
        if (month == 0) {
            month = 12;
        }
        int[] months = {1, 3, 5, 7, 8, 10, 12};
        for (int i = 0; i < months.length; i++) {
            if (months[i] == month) {
                return true;
            }
        }
        return false;
    }

    public static String getFullDateTime(String date, String time) {
        if (TextSupport.isEmpty(date) || TextSupport.isEmpty(time)) return null;
        try {
            boolean inferYear = date.split("-").length == 2;
            int year = ParserTime.now().get(Calendar.YEAR);
            Calendar now = ParserTime.now();
            now.set(Calendar.SECOND, 0);
            now.set(Calendar.MILLISECOND, 0);
            for (int y = year; y <= year + 8; y++) {
                String full = (inferYear ? y + "-" : "") + date + " " + time;
                java.text.SimpleDateFormat format = ParserTime.format("yyyy-MM-dd HH:mm");
                java.util.Date value;
                try { value = format.parse(full); }
                catch (java.text.ParseException invalid) { if (inferYear) continue; else return null; }
                if (!inferYear || !value.before(now.getTime())) return format.format(value);
            }
        } catch (IllegalArgumentException invalid) { return null; }
        return null;
    }

    public static String formatTime(String time) {
        if (!validTime(time)) return null;
        String[] parts = time.split(":");
        return String.format(java.util.Locale.ROOT, "%02d:%02d", Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
    }

    public static String formatWeekTime(String date, String time) {
        if(TextSupport.isEmpty(date) && TextSupport.isEmpty(time)) return null;

        Calendar calendar = ParserTime.now();
        String[] dateParts = date.split("\\-");
        if(dateParts==null || dateParts.length!=3){
            return null;
        }

        int year = DateTimeHelper.getIntegerValue(dateParts[0]);
        int month = DateTimeHelper.getIntegerValue(dateParts[1]);
        int day = DateTimeHelper.getIntegerValue(dateParts[2]);

        calendar.set(Calendar.YEAR,year);
        calendar.set(Calendar.MONTH,month-1);
        calendar.set(Calendar.DAY_OF_MONTH,day);

        String[] timeParts = time.split(TextPattern.TIME_SEPATOR);
        if(timeParts==null || timeParts.length!=2){
            return null;
        }

        int hour = DateTimeHelper.getIntegerValue(timeParts[0]);
        int min = DateTimeHelper.getIntegerValue(timeParts[1]);

        calendar.set(Calendar.HOUR_OF_DAY,hour);
        calendar.set(Calendar.MINUTE,min);

        return ParserTime.format("E HH:mm").format(calendar.getTimeInMillis());


    }

    public static String formatMonthTime(String date, String time) {
        if (TextSupport.isEmpty(date) || TextSupport.isEmpty(time)) return null;
        int day = getIntegerValue(date);
        if (day < 1 || day > 31 || !validTime(time)) return null;
        return String.format(java.util.Locale.ROOT, "%02d %s", day, time);
    }

    private static boolean validTime(String time) {
        if (time == null || !time.matches("[0-9]{1,2}:[0-9]{1,2}")) return false;
        String[] parts = time.split(":");
        return Integer.parseInt(parts[0]) <= 23 && Integer.parseInt(parts[1]) <= 59;
    }

    public static String dateNumberTextToNumber(String dateText) {
        if (TextSupport.isEmpty(dateText)) return null;
        try {
            java.util.List<com.smartian.v2.model.DateTimeNode> nodes = CalendarDateParser.parse(dateText);
            return nodes.isEmpty() ? null : nodes.get(nodes.size() - 1).resultText;
        } catch (IllegalArgumentException invalid) { return null; }
    }
    public static String replaceChineseNumberToArbirc(String dateText) {
        if (dateText == null) return WORD_EMPTY;
        dateText = dateText.replace("两", "二").replace("〇", "零");
        for (int i = 0; i< TextPattern.CHINESE_WORD_NUMBER.length; i++){
            String ch = TextPattern.CHINESE_WORD_NUMBER[i];
            dateText = dateText.replaceAll(ch,String.valueOf(i));
        }
        for (int i=0;i<CHINES_NUMBER_UNITS.length;i++) {
            dateText = makeUnitWordToNumber(dateText, CHINES_NUMBER_UNITS[i], (int) Math.pow(10,i+1));
        }
        return dateText;
    }

    private static String makeUnitWordToNumber(String message, String unit, int delta) {

        if(TextSupport.isEmpty(message)) {
            return TextPattern.WORD_EMPTY;
        }
        if(!message.contains(unit)) {
            return message;
        }

        for (int i=1;i<10;i++){  //时间
            for (int j=1;j<delta;j++){
                int dx = delta / 10;
                if(j<dx) {
                    if (message.contains(i + unit +"0"+ j)) {
                        message = message.replaceAll(i + unit+"0" + j, i + "0" + j);
                    }
                }else {
                    if (message.contains(i + unit + j)) {
                        message = message.replaceAll(i + unit + j, i + "" + j);
                    }
                }
            }
            if(message.contains(i+unit)) {
                message = message.replaceAll(i + unit, (i*delta)+"");
            }
        }
        for (int j=1;j<delta;j++){
            if(message.contains(unit+j)) {
                message = message.replaceAll(unit+j,"1"+j);
            }
        }
        message = message.replaceAll(unit,delta+"");
        return message;
    }
    public static String getToday() {
        Calendar today = ParserTime.now();
        return ParserTime.format("yyyy-MM-dd").format(today.getTime());
    }
    public static String getCurrentDateTime() {
        Calendar today = ParserTime.now();
        return ParserTime.format("yyyy-MM-dd HH:mm").format(today.getTime());
    }
    public static String getTomorrow() {
        Calendar today = ParserTime.now();
        today.add(Calendar.DAY_OF_MONTH,1);
        return ParserTime.format("yyyy-MM-dd").format(today.getTime());
    }
    public static String getTomorrowTomorrow() {
        Calendar today = ParserTime.now();
        today.add(Calendar.DAY_OF_MONTH,2);
        return ParserTime.format("yyyy-MM-dd").format(today.getTime());
    }
    public static String readFirstNumber(String textWithNumber) {

        if(TextSupport.isEmpty(textWithNumber)) return WORD_EMPTY;
        StringBuilder sb = new StringBuilder();
        for (int i=0;i<textWithNumber.length();i++){
            char ch = textWithNumber.charAt(i);
            if(ch>='0' && ch<='9'){
                sb.append(ch);
            }else{
                if(sb.length()>0) break;
            }
        }
        return sb.toString();
    }
    public static String makeWeekToDate(String weekDay) {

        if(TextSupport.isEmpty(weekDay)) return WORD_EMPTY;
        int dayOfWeek = Integer.parseInt(weekDay);
        Calendar calendar = ParserTime.now();
        int weekday = calendar.get(Calendar.DAY_OF_WEEK) - 1;
        if(weekday==0){
            weekday = 7;
        }
        int days = dayOfWeek - weekday;
        if(days>=0){
            calendar.add(Calendar.DAY_OF_WEEK,days);
        }else{
            calendar.add(Calendar.DAY_OF_WEEK,days+7);
        }
        return ParserTime.format("yyyy-MM-dd").format(calendar.getTimeInMillis());
    }
    public static String timeNumberToNumber(String time) {
        if(TextSupport.isEmpty(time)) return WORD_EMPTY;
        String timeText = replaceChineseNumberToArbirc(time);

        timeText = timeText.replaceAll(TextPattern.WORD_HOUR_POINT,":").replaceAll(TextPattern.WORD_MINUTE,"");
        timeText = timeText.replaceAll(TextPattern.WORD_TIME_AFTER,"");
        Matcher matcher = TextPattern.REG_EXP_TIME.matcher(timeText);
        if(matcher.matches()){
            return timeText;
        }
        return WORD_EMPTY;
    }

    public static String fourPiceTimeNumberToNumber(String time) {

        if(TextSupport.isEmpty(time)) return WORD_EMPTY;
        String timeText = replaceChineseNumberToArbirc(time);

        timeText = timeText.replaceAll(TextPattern.WORD_HOUR_POINT,":")
                .replaceAll(TextPattern.WORD_MINUTE,"");

        timeText = timeText.replaceAll(TextPattern.WORD_TIME_MID_DAY,"12:");

        for (int i=0;i<24;i++) {
            for (int k = 1; k < 4; k++) {
                String word = i + ":" + k + "刻";
                if (!timeText.contains(word)) {
                    continue;
                }
                timeText = timeText.replaceAll(word, i + ":" + (k * 15) + "");
            }
        }
        Matcher matcher = TextPattern.REG_EXP_TIME.matcher(timeText);
        if(matcher.matches()){
            return timeText;
        }
        return WORD_EMPTY;
    }

    public static String entireTimeNumberToNumber(String time) {
        if(TextSupport.isEmpty(time)) return WORD_EMPTY;
        String timeText = replaceChineseNumberToArbirc(time);

        if(timeText.contains(WordConstant.DOT_HALF_TEXT)) {
            timeText = timeText.replaceAll(WordConstant.DOT_HALF_TEXT, WordConstant.DOT_HALF_TEXT_2);
        }
        String  min = readNextNumberAtFlag(timeText,TextPattern.WORD_HOUR_POINT);
        String  hour  = readFirstNumber(timeText);
        int numHour = getIntegerValue(hour);
        int numMinute = getIntegerValue(min);
        if(numHour==24){
            numHour = 0;
        }
        return numHour+":"+numMinute;

    }

    public static int getIntegerValue(String numText) {

        try{
            if(TextSupport.isEmpty(numText)) return 0;
            if(!TextSupport.isDigitsOnly(numText)) return 0;
            return  Integer.parseInt(numText);
        }catch (Exception e){
            e.printStackTrace();
        }

        return 0;
    }
    public static String readPrevNumberAtFlag(String text, String word) {
        if(!text.contains(word)) return null;
        int startIndex = text.indexOf(word);
        String strNum = "";
        for (int i=startIndex-1;i>=0;i--){
            char ch = text.charAt(i);
            if(ch>='0' && ch<='9'){
                strNum = ch+strNum;
            }else{
                if(strNum.length()>0) break;
            }
        }
        return strNum;
    }
    public static String readNextNumberAtFlag(String text, String word) {
        if(!text.contains(word)) return null;
        int startIndex = text.lastIndexOf(word) + word.length();
        String strNum = "";
        for (int i=startIndex;i<text.length();i++){
            char ch = text.charAt(i);
            if(ch>='0' && ch<='9'){
                strNum = strNum+ch;
            }else{
                if(strNum.length()>0) break;
            }
        }
        return strNum;
    }

    public static String getCurrentTime( ) {
        return ParserTime.format("HH:mm").format(ParserTime.millis());
    }

    public static DateTimeNode tryGetYearNode(String sourceText) {

        DateTimeNode dateTimeNode = new DateTimeNode();
        dateTimeNode.index = -1;
        dateTimeNode.type = DateTimeNode.TYPE_LOCATOR;

        if(TextSupport.isEmpty(sourceText)) {
            return dateTimeNode;
        }

        String[] YEAR_MATCHES = new String[]{
                TextPattern.WORD_THIS_YEAR,
                TextPattern.WORD_NEXT_YEAR,
                TextPattern.WORD_NEXT_NEXT_YEAR
        };

        Calendar calendar = ParserTime.now();
        int YEAR = calendar.get(Calendar.YEAR);

        for (int i=0;i<YEAR_MATCHES.length;i++){
            Matcher matcher = Pattern.compile(YEAR_MATCHES[i]).matcher(sourceText);
            if(matcher.find()){
                String yearName = matcher.group();
                int startIndex = matcher.start();
                if(startIndex>=dateTimeNode.index) {
                    dateTimeNode.text = yearName;
                    dateTimeNode.index = startIndex;
                    dateTimeNode.resultText = String.format("%s", (YEAR + i));
                }
            }
        }

        Matcher matcher = TextPattern.REG_EXP_YEAR_ONLY.matcher(sourceText);
        int THIS_YEAR = ParserTime.now().get(Calendar.YEAR);

        while (matcher.find()){
            String group = matcher.group();
            int startIndex = matcher.start();

            String year = DateTimeHelper.readPrevNumberAtFlag(group, TextPattern.WORD_YEAY);
            int Y = DateTimeHelper.getIntegerValue(year);

            if(Y/100==0){
                Y = (THIS_YEAR/1000)*1000 + Y;
            }
            THIS_YEAR = Y;

            if(startIndex>=dateTimeNode.index) {
                dateTimeNode.text = group;
                dateTimeNode.index = startIndex;
                dateTimeNode.resultText = String.format("%s", (THIS_YEAR));
            }
        }
        return dateTimeNode;
    }
}
