package com.newtube.mobile.ui.playback;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The "0:40" / "1:02:03" stamps in a video's description, which seek the video when tapped. */
final class DescriptionTimestamps {
    // h:mm:ss or m:ss, not part of a longer run of digits and colons (a ratio, a MAC address...).
    private static final Pattern STAMP =
            Pattern.compile("(?<![\\d:.])(?:(\\d{1,2}):([0-5]\\d)|(\\d{1,3})):([0-5]\\d)(?![\\d:])");

    static final class Stamp {
        final int start;
        final int end;
        final long positionMs;

        Stamp(int start, int end, long positionMs) {
            this.start = start;
            this.end = end;
            this.positionMs = positionMs;
        }
    }

    private DescriptionTimestamps() {
    }

    /** {@code durationMs}: stamps at or past it are left alone (a clock time); 0 or less = unknown. */
    static List<Stamp> find(CharSequence text, long durationMs) {
        List<Stamp> stamps = new ArrayList<>();
        Matcher matcher = STAMP.matcher(text);
        while (matcher.find()) {
            long minutes = matcher.group(1) != null
                    ? Long.parseLong(matcher.group(1)) * 60 + Long.parseLong(matcher.group(2))
                    : Long.parseLong(matcher.group(3));
            long positionMs = (minutes * 60 + Long.parseLong(matcher.group(4))) * 1000;
            if (durationMs <= 0 || positionMs < durationMs) {
                stamps.add(new Stamp(matcher.start(), matcher.end(), positionMs));
            }
        }
        return stamps;
    }
}
