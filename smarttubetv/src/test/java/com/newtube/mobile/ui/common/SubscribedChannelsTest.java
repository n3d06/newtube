package com.newtube.mobile.ui.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.newtube.mobile.ui.common.SubscribedChannels.Channel;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The channel row on top of Subscriptions. */
@RunWith(RobolectricTestRunner.class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = 34, application = android.app.Application.class)
public class SubscribedChannelsTest {
    private static final String PIC = "https://yt3.ggpht.com/";

    @Test
    public void theAvatarNamesTheChannelWhateverItsSize() {
        Map<String, String> avatars = new HashMap<>();
        avatars.put("UCa", PIC + "a=s240-c-k");
        avatars.put("UCb", PIC + "same=s240-c-k");
        avatars.put("UCc", PIC + "same=s240-c-k");
        Video shared = item("B", PIC + "same=s88-c-k", false);
        List<Channel> channels = SubscribedChannels.fromVideos(
                Arrays.asList(item("A", PIC + "a=s88-c-k", true), shared, item(null, PIC + "x=s88", false)), avatars);

        assertEquals(2, channels.size());
        assertEquals("UCa", channels.get(0).toVideo().channelId);
        assertNull(channels.get(1).id); // two channels on one picture
        assertSame(shared, channels.get(1).toVideo());
    }

    @Test
    public void newOnesLeadInYouTubesOrder() {
        List<Channel> channels = SubscribedChannels.newFirst(SubscribedChannels.fromVideos(Arrays.asList(
                item("A", null, false), item("B", null, true), item("C", null, false), item("D", null, true)), null));
        assertEquals("BDAC", channels.get(0).name + channels.get(1).name + channels.get(2).name + channels.get(3).name);
    }

    @Test
    public void onlyChannelsWithAnIdSurviveTheProcess() {
        List<Channel> restored = SubscribedChannels.fromJson(SubscribedChannels.toJson(Arrays.asList(
                new Channel("UCa", "Kênh \"A\"", PIC + "a", true, null), new Channel(null, "B", null, false, null))));
        assertEquals(1, restored.size());
        assertEquals("Kênh \"A\"", restored.get(0).name);
        assertEquals(PIC + "a", restored.get(0).avatarUrl);
        assertTrue(restored.get(0).hasNew);
        assertTrue(SubscribedChannels.fromJson("{broken").isEmpty());
        assertTrue(SubscribedChannels.fromJson(null).isEmpty());
    }

    @Test
    public void thePageSortsWithoutLosingYouTubesOrder() {
        List<Channel> row = SubscribedChannels.newFirst(SubscribedChannels.fromVideos(Arrays.asList(
                item("C", null, false), item("a", null, true), item("B", null, false)), null));
        assertEquals("CaB", names(SubscribedChannels.sorted(row, SubscribedChannels.SORT_RELEVANT)));
        assertEquals("aCB", names(SubscribedChannels.sorted(row, SubscribedChannels.SORT_NEW)));
        assertEquals("aBC", names(SubscribedChannels.sorted(row, SubscribedChannels.SORT_NAME)));
    }

    @Test
    public void aHandleIsReadFromTheChannelsAddress() throws Exception {
        assertEquals("@KIẾN", ChannelHandles.parse("{\"metadata\":{\"channelMetadataRenderer\":"
                + "{\"vanityChannelUrl\":\"http://www.youtube.com/@KI%E1%BA%BEN\"}}}"));
        assertNull(ChannelHandles.parse("{}"));
    }

    @Test
    public void aVideosOwnerIsReadFromItsWatchPage() throws Exception {
        assertEquals("UCx", ChannelAvatars.parseOwner("{\"contents\":{\"twoColumnWatchNextResults\":{\"results\":"
                + "{\"results\":{\"contents\":[{},{\"videoSecondaryInfoRenderer\":{\"owner\":{\"videoOwnerRenderer\":"
                + "{\"navigationEndpoint\":{\"browseEndpoint\":{\"browseId\":\"UCx\"}}}}}},{}]}}}}}"));
        assertNull(ChannelAvatars.parseOwner("{}"));
    }

    @Test
    public void youTubesNamesForLanguages() {
        assertEquals("vi", WebApi.language(new java.util.Locale("vi", "VN")));
        assertEquals("id", WebApi.language(new java.util.Locale("in")));
        assertEquals("zh-TW", WebApi.language(java.util.Locale.TAIWAN));
    }

    private static String names(List<Channel> channels) {
        StringBuilder names = new StringBuilder();
        for (Channel channel : channels) {
            names.append(channel.name);
        }
        return names.toString();
    }

    private static Video item(String title, String avatar, boolean hasNew) {
        Video video = new Video();
        video.title = title;
        video.cardImageUrl = avatar;
        video.hasNewContent = hasNew;
        return video;
    }
}
