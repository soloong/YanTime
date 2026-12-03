package com.smartian.v2.model;

import java.io.Serializable;
import java.util.List;

/**
 * Created by tianweitong on 2020/3/15.
 */

public class ScheduleTaskBean implements Serializable{
    private int fraquent;
    private int repeatType;
    private String sourceText;
    private String dateTime;
    private String dateTimeFormat;
    private List<DateTimeNode> dateTimeNodes;
    private String repeatText;
    private CalendarRecurrence calendarRecurrence;
    public CalendarRecurrence getCalendarRecurrence() { return calendarRecurrence; }
    public void setCalendarRecurrence(CalendarRecurrence rule) { calendarRecurrence = rule; }
    /** Keep dateTimeNodes when persisting alarms so movable dates can be recalculated. */
    public AnnualDateRule getAnnualDateRule() {
        if (dateTimeNodes != null) for (DateTimeNode node : dateTimeNodes) {
            if (node.type == DateTimeNode.TYPE_DATE && node.annualRule != null) return node.annualRule;
        }
        return null;
    }
    public int getFraquent() {
        return fraquent;
    }
    public void setFraquent(int fraquent) {
        this.fraquent = fraquent;
    }
    public int getRepeatType() {
        return repeatType;
    }
    public void setRepeatType(int repeatType) {
        this.repeatType = repeatType;
    }
    public String getSourceText() {
        return sourceText;
    }
    public void setSourceText(String sourceText) {
        this.sourceText = sourceText;
    }
    public String getDateTime() {
        return dateTime;
    }
    public void setDateTime(String dateTime) {
        this.dateTime = dateTime;
    }
    public String getDateTimeFormat() {
        return dateTimeFormat;
    }
    public void setDateTimeFormat(String dateTimeFormat) {
        this.dateTimeFormat = dateTimeFormat;
    }
    public List<DateTimeNode> getDateTimeNodes() {
        return dateTimeNodes;
    }
    public void setDateTimeNodes(List<DateTimeNode> dateTimeNodes) {
        this.dateTimeNodes = dateTimeNodes;
    }
    public void setRepeatText(String repeatText) {
        this.repeatText = repeatText;
    }
    public String getRepeatText() {
        return repeatText;
    }

    @Override
    public String toString() {
        return "ScheduleTaskBean{" +
                "fraquent=" + fraquent +
                ", repeatType=" + repeatType +
                ", sourceText='" + sourceText + '\'' +
                ", dateTime='" + dateTime + '\'' +
                ", dateTimeFormat='" + dateTimeFormat + '\'' +
                ", dateTimeNodes=" + dateTimeNodes +
                ", repeatText='" + repeatText + '\'' +
                '}';
    }
}
