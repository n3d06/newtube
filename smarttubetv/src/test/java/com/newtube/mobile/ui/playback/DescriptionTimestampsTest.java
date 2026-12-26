package com.newtube.mobile.ui.playback;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.List;

public class DescriptionTimestampsTest {
    private static String found(String text, long durationMs) {
        StringBuilder result = new StringBuilder();
        List<DescriptionTimestamps.Stamp> stamps = DescriptionTimestamps.find(text, durationMs);
        for (DescriptionTimestamps.Stamp stamp : stamps) {
            result.append(text, stamp.start, stamp.end).append('=').append(stamp.positionMs / 1000).append(' ');
        }
        return result.toString().trim();
    }

    @Test
    public void readsMinutesAndHours() {
        assertEquals("0:00=0 0:40=40 12:05=725 1:02:03=3723 100:20=6020",
                found("0:00 - Intro\n0:40 - Top 5\n(12:05) [1:02:03] 100:20", 0));
    }

    @Test
    public void skipsStampsPastTheEnd() {
        assertEquals("0:40=40", found("0:40 Top 5, live at 20:30", 600_000));
    }

    @Test
    public void ignoresWhatIsNotAStamp() {
        assertEquals("", found("16:9, 1:75, 12:34:56:78, 4:5, 1:2:03, 1234:56", 0));
    }
}
