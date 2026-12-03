package com.smartian.v2.model;

import com.smartian.v2.utils.TextSupport;

import java.io.Serializable;

/**
 * Created by tianweitong on 2020/3/13.
 */

public class DateTimeNode implements Comparable<DateTimeNode>, Serializable {

    public final static int TYPE_DATE = 0;
    public final static int TYPE_TIME = 1;
    public final static int TYPE_LOCATOR = 3;
    public enum Origin { EXPLICIT, CURRENT_TIME, PERIOD_DEFAULT, INFERRED_DATE }
    public Origin origin = Origin.EXPLICIT;
    public String text;
    public int index;
    public String resultText;
    public int type = TYPE_DATE;
    public String locatorText;
    /** Full date retained for relative durations longer than a day. */
    public String relativeDate;
    public com.smartian.v2.model.AnnualDateRule annualRule;

    @Override
    public String toString() {
        return "DateTimeNode{" +
                "text='" + text + '\'' +
                ", index=" + index +
                ", resultText='" + resultText + '\'' +
                ", type=" + type +
                ", locatorText='" + locatorText + '\'' +
                '}';
    }

    @Override
    public int compareTo(DateTimeNode o) {

        int order = (index < o.index ? -1 : index == o.index ? 0 : 1);
        if (order != 0) return order;
        order = (TextSupport.isEmpty(resultText) ? 0 : 1) - (TextSupport.isEmpty(o.resultText) ? 0 : 1);
        if (order != 0) return order;
        order = (TextSupport.isEmpty(locatorText) ? 0 : 1) - (TextSupport.isEmpty(o.locatorText) ? 0 : 1);
        if (order != 0) return order;
        return (text == null ? 0 : text.length()) - (o.text == null ? 0 : o.text.length());
    }
}
