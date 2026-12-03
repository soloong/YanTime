package com.smartian.v2.model;

import java.io.Serializable;
import java.util.Calendar;

/** An alarm relative to an event. Persist the nested event rule for recurring alarms. */
public class ReminderRelation implements Serializable {
    private static final long serialVersionUID = 1L;
    public ScheduleTaskBean event;
    public int advanceDays;
    public int advanceMinutes;

    public Calendar eventCutoff(Calendar reminderReference) {
        Calendar result = (Calendar) reminderReference.clone();
        result.add(Calendar.DAY_OF_MONTH, advanceDays);
        result.add(Calendar.MINUTE, advanceMinutes);
        return result;
    }

    public Calendar reminderTime(Calendar eventTime) {
        Calendar result = (Calendar) eventTime.clone();
        result.add(Calendar.MINUTE, -advanceMinutes);
        result.add(Calendar.DAY_OF_MONTH, -advanceDays);
        return result;
    }
}
