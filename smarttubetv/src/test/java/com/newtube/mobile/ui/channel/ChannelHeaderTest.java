package com.newtube.mobile.ui.channel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

@RunWith(RobolectricTestRunner.class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = 34, application = android.app.Application.class)
public class ChannelHeaderTest {
    private static final String METADATA = "\"metadata\":{\"channelMetadataRenderer\":{\"title\":\"Phê Game\","
            + "\"description\":\"About\\nus \",\"externalId\":\"UCx\"}}";

    @Test
    public void readsWhatTheHeaderShows() throws Exception {
        ChannelHeader header = ChannelHeader.parse("{\"header\":{\"pageHeaderRenderer\":{\"content\":{\"pageHeaderViewModel\":{"
                + "\"title\":{\"dynamicTextViewModel\":{\"text\":{\"content\":\"Phê Game\",\"attachmentRuns\":[{}]}}},"
                + "\"image\":{\"decoratedAvatarViewModel\":{\"avatar\":{\"avatarViewModel\":{\"image\":{\"sources\":[{\"url\":\"small\"},{\"url\":\"big\"}]}}}}},"
                + "\"metadata\":{\"contentMetadataViewModel\":{\"metadataRows\":[{\"metadataParts\":[{\"text\":{\"content\":\"@daylaphegame\"}}]},"
                + "{\"metadataParts\":[{\"text\":{\"content\":\"835 N người đăng ký\"}},{\"text\":{\"content\":\"3,4 N video\"}}]}]}},"
                + "\"banner\":{\"imageBannerViewModel\":{\"image\":{\"sources\":[{\"url\":\"https://b/x=w1060-fcrop\"}]}}}}}}}," + METADATA + "}");
        assertEquals("UCx", header.id);
        assertEquals("Phê Game", header.name);
        assertTrue(header.verified);
        assertEquals("@daylaphegame", header.handle);
        assertEquals("835 N người đăng ký • 3,4 N video", header.stats);
        assertEquals("About\nus", header.description);
        assertEquals("big", header.avatarUrl);
        assertTrue(header.bannerUrl.startsWith("https://b/x=w1080-fcrop64=1,32b75a57cd48a5a8"));
    }

    @Test
    public void aBareChannelHasOnlyAName() throws Exception {
        ChannelHeader header = ChannelHeader.parse(
                "{\"header\":{\"pageHeaderRenderer\":{\"content\":{\"pageHeaderViewModel\":{}}}}," + METADATA + "}");
        assertEquals("Phê Game", header.name);
        assertTrue(header.tabs.isEmpty());
        assertFalse(header.verified);
        assertNull(header.handle);
        assertNull(header.bannerUrl);
    }

    @Test
    public void namesTheTabsThePageShows() throws Exception {
        ChannelHeader header = ChannelHeader.parse("{\"contents\":{\"twoColumnBrowseResultsRenderer\":{\"tabs\":["
                + tab("Trang chủ", "EghmZWF0dXJlZPIGBAoCMgA%3D") + "," + tab("Video", "EgZ2aWRlb3PyBgQKAjoA") + ","
                + tab("Shorts", "EgZzaG9ydHPyBgUKA5oBAA%3D%3D") + "," + tab("Bài đăng", "EgVwb3N0c_IGBAoCSgA%3D") + ","
                + tab("Danh sách phát", "EglwbGF5bGlzdHPyBgoKCEIGCgIQaCIA") + ",{}]}},"
                + "\"header\":{\"pageHeaderRenderer\":{\"content\":{\"pageHeaderViewModel\":{}}}}," + METADATA + "}");
        assertEquals("{VIDEOS=Video, PLAYLISTS=Danh sách phát, POSTS=Bài đăng}", header.tabs.toString());
    }

    private static String tab(String title, String params) {
        return "{\"tabRenderer\":{\"title\":\"" + title + "\",\"endpoint\":{\"browseEndpoint\":{\"params\":\"" + params + "\"}}}}";
    }

    @Test
    public void aPageOfAnotherKindHasNoHeader() throws Exception {
        assertNull(ChannelHeader.parse("{}"));
    }
}
