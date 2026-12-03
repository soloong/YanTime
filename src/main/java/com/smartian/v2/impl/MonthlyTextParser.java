package com.smartian.v2.impl;

import com.smartian.v2.utils.ParserTime;

import com.smartian.v2.utils.TextSupport;

import com.smartian.v2.AbstractTextParser;
import com.smartian.v2.OpLog;
import com.smartian.v2.TextPattern;
import com.smartian.v2.filters.TextParserInterceptorManager;
import com.smartian.v2.model.DateTimeNode;
import com.smartian.v2.model.ScheduleTaskBean;
import com.smartian.v2.utils.DateTimeHelper;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Created by tianweitong on 2020/3/13.
 */

public class MonthlyTextParser extends AbstractTextParser {
    private int mFrequent = 1;
    private List<DateTimeNode> mDateTimeNodeList = new ArrayList<>();
    private volatile boolean mHasParsed = false;

    public MonthlyTextParser(String sourceText, String repeatText, int repeatTextIndex) {
        super(sourceText, repeatText, repeatTextIndex);
    }

    @Override
    public ScheduleTaskBean getScheduleTaskBean() {
        startHandler();
        OpLog.d("TextParser",mDateTimeNodeList+" , "+mFrequent+" "+getRepeatText());
        if(mDateTimeNodeList!=null) {
            Collections.sort(mDateTimeNodeList);
        }
        DateTimeNode dateNode = DateTimeHelper.findBestDateNode(mDateTimeNodeList,DateTimeNode.TYPE_DATE);
        DateTimeNode timeNode = DateTimeHelper.findBestDateNode(mDateTimeNodeList,DateTimeNode.TYPE_TIME);

        if(dateNode==null || timeNode==null){
            return null;
        }
        if(TextSupport.isEmpty(dateNode.resultText) || TextSupport.isEmpty(timeNode.resultText)){
            return null;
        }

        List<DateTimeNode> dateTimeNodes  = new ArrayList<>();

        dateTimeNodes.add(dateNode);
        dateTimeNodes.add(timeNode);

        String date = dateNode.resultText;
        String time = timeNode.resultText;
        String dateTime = DateTimeHelper.formatMonthTime(date,time);
        if(TextSupport.isEmpty(dateTime)) return null;

        ScheduleTaskBean scheduleTaskBean = new ScheduleTaskBean();
        scheduleTaskBean.setFraquent(mFrequent);
        scheduleTaskBean.setRepeatText(getRepeatText());
        scheduleTaskBean.setRepeatType(TextPattern.REPEAT_MONTHLY);
        scheduleTaskBean.setDateTime(dateTime);
        scheduleTaskBean.setDateTimeFormat(getDateTimeFormat());
        scheduleTaskBean.setSourceText(getSourceText());
        scheduleTaskBean.setDateTimeNodes(dateTimeNodes);

        return scheduleTaskBean;
    }

    private void startHandler() {
        if(!mHasParsed) {
            List<DateTimeNode> dateTimeNodes = startParse();
            if (dateTimeNodes != null) {
                mDateTimeNodeList.clear();
                dateTimeNodes = TextParserInterceptorManager.dispatchIntercept(this,TextPattern.REPEAT_MONTHLY,dateTimeNodes);
                mDateTimeNodeList.addAll(dateTimeNodes);
            }
            mHasParsed = true;
        }
    }

    private List<DateTimeNode> startParse() {

        List<DateTimeNode> dateTimeNodes = new ArrayList<>();
        String sourceText = getSourceText();
        if(TextSupport.isEmpty(sourceText)) return dateTimeNodes;
        mFrequent = parseFrequent();
        if(mFrequent<0) return dateTimeNodes;

        List<DateTimeNode> dateNodes = getParseDate();
        List<DateTimeNode> timeNodes = getParseTime();

        if(dateNodes.size()==0){
            int day = ParserTime.now().get(Calendar.DAY_OF_MONTH);

            DateTimeNode timeNode = new DateTimeNode();
            timeNode.text = "";
            timeNode.origin = DateTimeNode.Origin.INFERRED_DATE;
            timeNode.index = 0;
            timeNode.resultText = String.format("%s",day);
            timeNode.locatorText = "";
            timeNode.type = DateTimeNode.TYPE_DATE;
            dateNodes.add(timeNode);
        }
        if(timeNodes.size()==0) {
            String currentTime = DateTimeHelper.getCurrentTime();
            DateTimeNode dateTimeNode = new DateTimeNode();
            dateTimeNode.text = "";
            dateTimeNode.index = 0;
            dateTimeNode.resultText = currentTime;
            dateTimeNode.origin = DateTimeNode.Origin.CURRENT_TIME;
            dateTimeNode.locatorText = "";
            dateTimeNode.type = DateTimeNode.TYPE_TIME;
            timeNodes.add(dateTimeNode);
        }
        if(dateNodes!=null) {
            dateTimeNodes.addAll(dateNodes);
        }
        if(timeNodes!=null) {
            dateTimeNodes.addAll(timeNodes);
        }
        return dateTimeNodes;

    }

    @Override
    public List<DateTimeNode> getParseDate() {
        List<DateTimeNode> dtns = new ArrayList<>();
        String pattern = Pattern.quote(getRepeatText()) + "([零〇一二两三四五六七八九十0-9]+)(日|号)?";
        Matcher matcher = Pattern.compile(pattern).matcher(getSourceText());
        if (matcher.find()) {
            int day = Integer.parseInt(DateTimeHelper.replaceChineseNumberToArbirc(matcher.group(1)));
            if (day < 1 || day > 31) throw new com.smartian.v2.utils.AlarmParseException(com.smartian.v2.AlarmParseResult.ErrorCode.INVALID_DATE);
            DateTimeNode node = new DateTimeNode();
            node.text = matcher.group(1) + (matcher.group(2) == null ? "" : matcher.group(2));
            node.index = matcher.start(1);
            node.resultText = String.valueOf(day);
            dtns.add(node);
        }
        return dtns;
    }

    @Override
    public int parseFrequent() {
        String repeatText = getRepeatText();
        if(TextSupport.isEmpty(repeatText)) return -1;

        if(repeatText.contains(TextPattern.WORD_6_MONTH_IN_YEAR_ALIAS)){
            return 6;
        }
        if(repeatText.contains(TextPattern.WORD_3_MONTH_IN_YEAR_ALIAS)){
            return 3;
        }
        return super.parseFrequent();
    }

    @Override
    public boolean isValid() {
        startHandler();
        return mFrequent>0;
    }
    @Override
    public String getDateTimeFormat() {
        return "dd HH:mm";
    }
}
