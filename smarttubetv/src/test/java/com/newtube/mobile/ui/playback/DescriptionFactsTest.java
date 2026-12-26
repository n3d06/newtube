package com.newtube.mobile.ui.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

import java.util.Arrays;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = 34, application = android.app.Application.class)
public class DescriptionFactsTest {
    private static String answer(String factoids) {
        return "{\"engagementPanels\":[{\"engagementPanelSectionListRenderer\":{}},"
                + "{\"engagementPanelSectionListRenderer\":{\"content\":{\"structuredDescriptionContentRenderer\":{\"items\":["
                + "{\"videoDescriptionHeaderRenderer\":{" + factoids + "}},{}]}}}}]}";
    }

    private static String box(String value, String label) {
        return "{\"factoidRenderer\":{\"value\":{\"simpleText\":\"" + value + "\"},\"label\":{\"simpleText\":\"" + label
                + "\"},\"accessibilityText\":\"" + value + " " + label + "\"}}";
    }

    @Test
    public void readsLikesViewsAndDate() throws Exception {
        List<DescriptionFacts.Fact> facts = DescriptionFacts.parse(answer("\"factoid\":[" + box("1,9 N", "Lượt thích")
                + ",{\"viewCountFactoidRenderer\":{\"factoid\":" + box("230.830", "Lượt xem") + "}},"
                + box("1 thg 12", "2026") + "]"));
        assertEquals(3, facts.size());
        assertEquals("1,9 N", facts.get(0).value);
        assertEquals("230.830", facts.get(1).value);
        assertEquals("Lượt xem", facts.get(1).label);
        assertEquals("1 thg 12 2026", facts.get(2).spoken);
    }

    @Test
    public void hiddenLikesHaveNoBox() throws Exception {
        List<DescriptionFacts.Fact> facts = DescriptionFacts.parse(answer("\"factoid\":["
                + box("Thích", "Lượt thích") + "," + box("1 thg 12", "2026") + "]"));
        assertEquals(1, facts.size());
        assertEquals("2026", facts.get(0).label);
    }

    @Test
    public void aLiveVideoHasNone() throws Exception {
        assertTrue(DescriptionFacts.parse(answer("")).isEmpty());
        assertTrue(DescriptionFacts.parse("{}").isEmpty());
    }

    @Test
    public void findsHashtags() {
        assertEquals(Arrays.asList("#game", "#phêgame", "#2dgame"), DescriptionFacts.hashtags(
                "#game #phêgame\n(#Game) #71 https://a.b/c#top x#y #2dgame."));
        assertTrue(DescriptionFacts.hashtags("").isEmpty());
    }
}
