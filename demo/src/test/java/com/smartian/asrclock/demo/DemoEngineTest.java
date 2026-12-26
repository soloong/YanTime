package com.smartian.asrclock.demo;

import org.junit.Test;
import java.util.Calendar;
import static org.junit.Assert.*;

public class DemoEngineTest {
    @Test public void pastEventDoesNotBecomeTodaysReminder() {
        for (String source : new String[] {"昨天开会，提前半小时提醒我", "昨天下午三点开会，提前半小时提醒我"}) {
            DemoEngine.Run run = DemoEngine.parse(source, DemoEngine.reference("2026-12-26 11:42", "Asia/Shanghai"));
            assertEquals(com.smartian.v2.AlarmParseResult.ErrorCode.PAST_TIME, run.parsed.getErrorCode());
            assertNull(run.parsed.getTask());
            assertNull(run.parsed.getNextTriggerTime());
            assertTrue(run.upcoming.isEmpty());
        }
    }
    @Test public void tomorrowUsesDecember26Reference() {
        DemoEngine.Run run = DemoEngine.parse("明天下午三点开会，提前半小时提醒我", DemoEngine.reference("2026-12-26 11:00", "Asia/Shanghai"));
        assertEquals("2026-12-27 15:00", run.parsed.getEventTime());
        assertEquals("2026-12-27 14:30", run.parsed.getNextTriggerTime());
    }
    @Test public void allBuiltInSamplesMatch() {
        for (DemoSamples.Sample sample : DemoSamples.ALL) {
            DemoEngine.Run run = DemoEngine.parse(sample.source, DemoEngine.reference(sample.reference, "Asia/Shanghai"));
            assertTrue(sample.name + ": " + run.summary(), sample.matches(run.parsed));
        }
    }
    @Test public void recurringPreviewRecalculatesEachYear() {
        DemoEngine.Run run = DemoEngine.parse("每年清明上午九点提醒我", DemoEngine.reference("2027-01-01 10:30", "Asia/Shanghai"));
        assertEquals(5, run.upcoming.size());
        assertEquals("2027-04-05 09:00", run.upcoming.get(0));
        assertEquals("2028-04-04 09:00", run.upcoming.get(1));
        assertEquals("2029-04-04 09:00", run.upcoming.get(2));
        assertEquals("2027-04-05 09:00", run.parsed.getNextTriggerTime());
    }
    @Test public void eventAndReminderAreBothShown() {
        DemoEngine.Run run = DemoEngine.parse("明天下午三点开会，提前半小时提醒我", DemoEngine.reference("2026-12-03 10:30", "Asia/Shanghai"));
        assertEquals("2026-12-04 15:00", run.parsed.getEventTime());
        assertEquals("2026-12-04 14:30", run.parsed.getNextTriggerTime());
        assertEquals("开会", run.subject);
        assertEquals(1, run.upcoming.size());
        assertTrue(run.summary().contains("事件：2026-12-04 15:00"));
    }
    @Test public void referenceRequiresARealDateAndKnownZone() {
        for (String date : new String[] {"2026-02-30 10:30", "2026-12-03 25:00", "2026-12-03 10:30abc", "", null}) {
            try { DemoEngine.reference(date, "Asia/Shanghai"); fail("Accepted " + date); }
            catch (IllegalArgumentException expected) {}
        }
        try { DemoEngine.reference("2026-12-03 10:30", "Unknown/Zone"); fail("Unknown timezone"); }
        catch (IllegalArgumentException expected) {}
    }
    @Test public void failedParseHasNoFuturePreview() {
        DemoEngine.Run run = DemoEngine.parse("今天上午九点提醒我", DemoEngine.reference("2026-12-03 10:30", "Asia/Shanghai"));
        assertFalse(run.parsed.isSuccess()); assertTrue(run.upcoming.isEmpty());
        assertTrue(run.summary().contains("PAST_TIME"));
    }
    @Test public void selectedTimezoneIsRespected() {
        Calendar reference = DemoEngine.reference("2026-12-03 10:30", "UTC");
        assertEquals("UTC", reference.getTimeZone().getID());
        DemoEngine.Run run = DemoEngine.parse("明天九点提醒我", reference);
        assertEquals("UTC", run.zone); assertEquals("2026-12-04 09:00", run.parsed.getNextTriggerTime());
    }
    @Test public void exportRetainsCompleteRules() {
        DemoEngine.Run annual = DemoEngine.parse("每年清明上午九点提醒我", DemoEngine.reference("2027-01-01 10:30", "Asia/Shanghai"));
        String calendarJson = new com.google.gson.Gson().toJson(annual.parsed.getTask());
        assertTrue(calendarJson.contains("annualRule"));
        DemoEngine.Run advance = DemoEngine.parse("明天下午三点开会，提前半小时提醒我", DemoEngine.reference("2026-12-03 10:30", "Asia/Shanghai"));
        String relationJson = new com.google.gson.Gson().toJson(advance.parsed.getTask());
        assertTrue(relationJson.contains("reminderRelation"));
        assertTrue(relationJson.contains("advanceMinutes"));
    }
}
