package com.newtube.mobile.ui.channel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.liskovsoft.mediaserviceinterfaces.data.CommentGroup;
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

import java.util.Collections;

@RunWith(RobolectricTestRunner.class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = 34, application = android.app.Application.class)
public class PostCommentsTest {
    private static final String CHANNEL = "UCTF0ldaORTbCfx2ahvFfYWg";

    /** Made with the script whose tokens YouTube answered. */
    @Test
    public void buildsTheTokensOfBothOrders() {
        assertEquals("4qmFsgK5ARIoRkVjb21tZW50X3Bvc3RfZGV0YWlsX3BhZ2Vfd2ViX3RvcF9sZXZlbBqMAUVnVndiM04wYzZvRFh5SkpNQUI0QXNnQkFPb0JKRlZuYTNoQ2FWZFhZV2N6WTFKNE56Tm1jWGwxYUROaloxQTJUMlJmTVVzM1NpMDVSX0lCR0ZWRFZFWXdiR1JoVDFKVVlrTm1lREpoYUhaR1psbFhaemdCUWhCamIyMXRaVzUwY3kxelpXTjBhVzl1",
                PostComments.key(CHANNEL, "UgkxBiWWag3cRx73fqyuh3cgP6Od_1K7J-9G", false));
        assertEquals("4qmFsgK5ARIoRkVjb21tZW50X3Bvc3RfZGV0YWlsX3BhZ2Vfd2ViX3RvcF9sZXZlbBqMAUVnVndiM04wYzZvRFh5SkpNQUY0QXNnQkFPb0JKRlZuYTNoQ2FWZFhZV2N6WTFKNE56Tm1jWGwxYUROaloxQTJUMlJmTVVzM1NpMDVSX0lCR0ZWRFZFWXdiR1JoVDFKVVlrTm1lREpoYUhaR1psbFhaemdCUWhCamIyMXRaVzUwY3kxelpXTjBhVzl1",
                PostComments.key(CHANNEL, "UgkxBiWWag3cRx73fqyuh3cgP6Od_1K7J-9G", true));
    }

    /** As in the TV client's answer. */
    @Test
    public void buildsTheActionsOfTheLikeButton() {
        String post = "UgkxQcVCKY0ZQdW5X3nSh1dDorbMimfKmfNI";
        assertEquals("CAUaJFVna3hRY1ZDS1kwWlFkVzVYM25TaDFkRG9yYk1pbWZLbWZOSTgAWhhVQ1RGMGxkYU9SVGJDZngyYWh2RmZZV2fAAwI%3D",
                PostLikes.action(CHANNEL, post, true));
        assertEquals("CAUaJFVna3hRY1ZDS1kwWlFkVzVYM25TaDFkRG9yYk1pbWZLbWZOSTgBWhhVQ1RGMGxkYU9SVGJDZngyYWh2RmZZV2fAAwI%3D",
                PostLikes.action(CHANNEL, post, false));
    }

    @Test
    public void findsTheLikedPosts() throws Exception {
        assertEquals(Collections.singleton("b"), PostLikes.parse("{\"contents\":{\"tvBrowseRenderer\":{\"content\":"
                + "{\"tvSurfaceContentRenderer\":{\"content\":{\"sectionListRenderer\":{\"contents\":[{},{\"shelfRenderer\":"
                + "{\"content\":{\"horizontalListRenderer\":{\"items\":[{},{\"postRenderer\":{\"postId\":\"a\",\"voteStatus\":"
                + "\"INDIFFERENT\"}},{\"postRenderer\":{\"postId\":\"b\",\"voteStatus\":\"LIKE\"}}]}}}}]}}}}}}}"));
        assertTrue(PostLikes.parse("{}").isEmpty());
    }

    private static String entities(String... entities) {
        return "\"frameworkUpdates\":{\"entityBatchUpdate\":{\"mutations\":[{\"payload\":{}},"
                + String.join(",", entities) + "]}}";
    }

    private static String entity(String key, String content) {
        return "{\"payload\":{\"commentEntityPayload\":{\"key\":\"" + key + "\",\"properties\":{\"commentId\":\"id-" + key
                + "\",\"content\":" + content + ",\"publishedTime\":\"1 day ago\"},\"author\":{\"displayName\":\"@me\","
                + "\"avatarThumbnailUrl\":\"https://a\"},\"toolbar\":{\"likeCountNotliked\":\"18\"}}}}";
    }

    @Test
    public void readsCommentsWithTheirReplies() throws Exception {
        CommentGroup group = PostComments.parse("{\"onResponseReceivedEndpoints\":[{\"reloadContinuationItemsCommand\":{}},"
                + "{\"reloadContinuationItemsCommand\":{\"continuationItems\":[{\"commentThreadRenderer\":{"
                + "\"commentViewModel\":{\"commentViewModel\":{\"commentKey\":\"k\",\"pinnedText\":\"Pinned by @jawed\"}},"
                + "\"replies\":{\"commentRepliesRenderer\":{\"contents\":[{\"continuationItemRenderer\":{\"continuationEndpoint\":"
                + "{\"continuationCommand\":{\"token\":\"replies\"}}}}],\"viewReplies\":{\"buttonRenderer\":{\"text\":{\"runs\":"
                + "[{\"text\":\"3 replies\"}]}}}}}}},{\"commentThreadRenderer\":{\"commentViewModel\":{\"commentViewModel\":"
                + "{\"commentKey\":\"unknown\"}}}},{\"continuationItemRenderer\":{\"continuationEndpoint\":"
                + "{\"continuationCommand\":{\"token\":\"more\"}}}}]}}]," + entities(entity("k", "{\"content\":\"Hello\"}")) + "}");
        assertEquals(1, group.getComments().size());
        assertEquals("more", group.getNextCommentsKey());
        CommentItem item = group.getComments().get(0);
        assertEquals("id-k", item.getId());
        assertEquals("Hello", item.getMessage());
        assertEquals("@me", item.getAuthorName());
        assertEquals("https://a", item.getAuthorPhoto());
        assertEquals("1 day ago", item.getPublishedDate());
        assertEquals("18", item.getLikeCount());
        assertEquals("replies", item.getNestedCommentsKey());
        assertEquals("3 replies", item.getReplyCount());
        assertEquals("Pinned by @jawed", item.getPinnedLabel());
        assertNull(item.getMessageSpans());
    }

    @Test
    public void readsRepliesAndTheirLinks() throws Exception {
        CommentGroup group = PostComments.parse("{\"onResponseReceivedEndpoints\":[{\"appendContinuationItemsAction\":{"
                + "\"continuationItems\":[{\"commentViewModel\":{\"commentKey\":\"r\"}},{\"continuationItemRenderer\":{\"button\":"
                + "{\"buttonRenderer\":{\"command\":{\"continuationCommand\":{\"token\":\"more replies\"}}}}}}]}}],"
                + entities(entity("r", "{\"content\":\"🔥 1:05 site @her\",\"styleRuns\":[{\"startIndex\":0,\"length\":2,"
                + "\"weightLabel\":\"FONT_WEIGHT_MEDIUM\"}],\"commandRuns\":["
                + link(3, 4, "\"watchEndpoint\":{\"videoId\":\"v\",\"startTimeSeconds\":65}") + ","
                + link(8, 4, "\"urlEndpoint\":{\"url\":\"https://x\"}") + ","
                + link(13, 40, "\"commandMetadata\":{\"webCommandMetadata\":{\"url\":\"/@her\"}},\"browseEndpoint\":{}") + "]}")) + "}");
        assertEquals("more replies", group.getNextCommentsKey());
        CommentItem reply = group.getComments().get(0);
        assertNull(reply.getNestedCommentsKey());
        CommentItem.Span bold = reply.getMessageSpans().get(0);
        assertTrue(bold.bold);
        CommentItem.Span time = reply.getMessageSpans().get(1);
        assertEquals("1:05", reply.getMessage().substring(time.start, time.end));
        assertEquals("v", time.videoId);
        assertEquals(65, time.startTimeSeconds);
        assertEquals("https://x", reply.getMessageSpans().get(2).url);
        CommentItem.Span mention = reply.getMessageSpans().get(3);
        assertEquals("https://www.youtube.com/@her", mention.url);
        assertEquals("@her", reply.getMessage().substring(mention.start, mention.end));
    }

    private static String link(int start, int length, String command) {
        return "{\"startIndex\":" + start + ",\"length\":" + length + ",\"onTap\":{\"innertubeCommand\":{" + command + "}}}";
    }

    @Test
    public void aRefusalInsideAnAnswerIsAnError() throws Exception {
        PostLikes.checkAccepted("{\"actionResults\":[{\"status\":\"STATUS_SUCCEEDED\"}]}");
        PostLikes.checkAccepted("{}");
        org.junit.Assert.assertThrows(java.io.IOException.class, () -> PostLikes.checkAccepted("{\"actionResults\":[{\"status\": \"STATUS_FAILED\"}]}"));
    }
}
