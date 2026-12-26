package com.newtube.mobile.ui.channel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.text.Spanned;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

import java.util.Arrays;

@RunWith(RobolectricTestRunner.class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = 34, application = android.app.Application.class)
public class ChannelPostTest {
    private static final String AUTHOR = "\"postId\":\"Ugk1\",\"authorEndpoint\":{\"browseEndpoint\":{\"browseId\":\"UCx\"}},\"authorText\":{\"runs\":[{\"text\":\"Phê Game\"}]},"
            + "\"authorThumbnail\":{\"thumbnails\":[{\"url\":\"//a/small\"},{\"url\":\"//a/big\"}]},";
    private static final String NEXT = "{\"continuationItemRenderer\":{\"continuationEndpoint\":{\"continuationCommand\":{\"token\":\"more\"}}}}";

    private static ChannelPost.Page first(String... items) throws Exception {
        return ChannelPost.parse("{\"contents\":{\"twoColumnBrowseResultsRenderer\":{\"tabs\":[{\"tabRenderer\":{}},"
                + "{\"tabRenderer\":{\"content\":{\"sectionListRenderer\":{\"contents\":[{\"itemSectionRenderer\":{\"contents\":["
                + String.join(",", items) + "]}}]}}}}]}}}");
    }

    private static String post(String fields) {
        return "{\"backstagePostThreadRenderer\":{\"post\":{\"backstagePostRenderer\":{" + AUTHOR + fields + "}}}}";
    }

    @Test
    public void readsTextLinksPicturesAndCounts() throws Exception {
        ChannelPost.Page page = first(post("\"contentText\":{\"runs\":[{\"text\":\"Look: \"},{\"text\":\"here\",\"navigationEndpoint\":"
                + "{\"commandMetadata\":{\"webCommandMetadata\":{\"url\":\"/watch?v=abc\"}}}}]},"
                + "\"publishedTimeText\":{\"runs\":[{\"text\":\"1 day ago\"}]},\"voteCount\":{\"simpleText\":\"630\"},"
                + "\"actionButtons\":{\"commentActionButtonsRenderer\":{\"replyButton\":{\"buttonRenderer\":{\"text\":{\"simpleText\":\"43\"}}}}},"
                + "\"backstageAttachment\":{\"backstageImageRenderer\":{\"image\":{\"thumbnails\":[{\"url\":\"https://p\",\"width\":800,\"height\":400}]}}}"), NEXT);
        assertEquals("more", page.next);
        ChannelPost post = page.posts.get(0);
        assertEquals("Ugk1", post.id);
        assertEquals("UCx", post.channelId);
        assertEquals("Phê Game", post.author);
        assertEquals("https://a/big", post.avatarUrl);
        assertEquals("1 day ago", post.time);
        assertEquals("Look: here", post.text.toString());
        ChannelPost.Link[] links = ((Spanned) post.text).getSpans(0, post.text.length(), ChannelPost.Link.class);
        assertEquals("https://www.youtube.com/watch?v=abc", links[0].url);
        assertEquals(2f, post.images.get(0).ratio, 0f);
        assertEquals("630", post.likes);
        assertEquals("43", post.comments);
    }

    @Test
    public void readsWhatIsAttached() throws Exception {
        ChannelPost.Page page = first(
                post("\"backstageAttachment\":{\"pollRenderer\":{\"choices\":[{\"text\":{\"runs\":[{\"text\":\"Yes\"}]}},{\"text\":{\"runs\":[{\"text\":\"No\"}]}}],\"totalVotes\":{\"simpleText\":\"2 votes\"}}}"),
                post("\"backstageAttachment\":{\"videoRenderer\":{\"videoId\":\"v1\",\"title\":{\"runs\":[{\"text\":\"A video\"}]}}}"),
                post("\"backstageAttachment\":{\"playlistRenderer\":{\"playlistId\":\"PL1\",\"title\":{\"simpleText\":\"A list\"},\"videoCount\":\"9\"}}"),
                post("\"backstageAttachment\":{\"videoRenderer\":{}}"));
        assertEquals(Arrays.asList("Yes", "No"), page.posts.get(0).choices);
        assertEquals("2 votes", page.posts.get(0).votes);
        assertEquals("v1", page.posts.get(1).video.videoId);
        assertEquals("PL1", page.posts.get(2).video.playlistId);
        assertNull(page.posts.get(3).video);
        assertNull(page.next);
    }

    @Test
    public void aSharedPostIsItsSharers() throws Exception {
        ChannelPost post = first("{\"backstagePostThreadRenderer\":{\"post\":{\"sharedPostRenderer\":{\"postId\":\"Ugk2\","
                + "\"displayName\":{\"runs\":[{\"text\":\"Sharer\"}]},\"voteCount\":{\"simpleText\":\"7\"},"
                + "\"originalPost\":{\"backstagePostRenderer\":{" + AUTHOR + "\"voteCount\":{\"simpleText\":\"630\"}}}}}}}").posts.get(0);
        assertEquals("Ugk2", post.id);
        assertEquals("", post.channelId);
        assertEquals("Sharer", post.author);
        assertEquals("7", post.likes);
    }

    @Test
    public void readsTheNextPage() throws Exception {
        ChannelPost.Page page = ChannelPost.parse("{\"onResponseReceivedEndpoints\":[{\"appendContinuationItemsAction\":{\"continuationItems\":["
                + post("\"contentText\":{\"runs\":[{\"text\":\"Older\"}]}") + "," + NEXT + "]}}]}");
        assertEquals("Older", page.posts.get(0).text.toString());
        assertEquals("more", page.next);
    }
}
