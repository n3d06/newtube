package com.newtube.mobile.ui.channel;

import androidx.annotation.VisibleForTesting;

import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.youtubeapi.common.helpers.PostDataHelper;
import com.liskovsoft.youtubeapi.service.YouTubeSignInService;
import com.liskovsoft.youtubeapi.utils.UtilsService;
import com.newtube.mobile.ui.common.Json;
import com.newtube.mobile.ui.common.WebApi;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.reactivex.rxjava3.core.Observable;

/**
 * NEWTUBE(channel-tabs): the account's likes on a channel's posts. The posts themselves are read
 * without the account ({@link ChannelPost}); the TV client's channel page, which can be signed in,
 * has a row of the latest ones.
 */
final class PostLikes {
    private static final String FIELDS = "contents.tvBrowseRenderer.content.tvSurfaceContentRenderer.content."
            + "sectionListRenderer.contents.shelfRenderer.content.horizontalListRenderer.items."
            + "postRenderer(postId,voteStatus)";

    private PostLikes() {
    }

    /** Ids of the channel's latest posts that the account likes; none when signed out. */
    static Observable<Set<String>> load(String channelId) {
        return RxHelper.fromCallable(() -> {
            if (!YouTubeSignInService.instance().isSigned()) {
                return new HashSet<String>();
            }
            String id = UtilsService.canonicalChannelId(channelId);
            if (id == null) {
                throw new IOException("no such channel");
            }
            YouTubeSignInService.instance().checkAuth();
            String body = PostDataHelper.createQueryTV("\"browseId\":" + JSONObject.quote(id));
            return parse(WebApi.postSigned("browse", body, FIELDS));
        });
    }

    @VisibleForTesting
    static Set<String> parse(String json) throws JSONException {
        Set<String> liked = new HashSet<>();
        JSONArray shelves = Json.array(Json.at(new JSONObject(json), "contents", "tvBrowseRenderer", "content",
                "tvSurfaceContentRenderer", "content", "sectionListRenderer"), "contents");
        for (int i = 0; i < shelves.length(); i++) {
            JSONArray items = Json.array(Json.at(shelves.optJSONObject(i), "shelfRenderer", "content",
                    "horizontalListRenderer"), "items");
            for (int j = 0; j < items.length(); j++) {
                JSONObject post = Json.at(items.optJSONObject(j), "postRenderer");
                if (post != null && "LIKE".equals(post.optString("voteStatus"))) {
                    liked.add(post.optString("postId"));
                }
            }
        }
        return liked;
    }

    /** Likes the post, or takes the like back; an error when YouTube did not accept it. */
    static Observable<Boolean> set(String channelId, String postId, boolean liked) {
        return RxHelper.fromCallable(() -> {
            YouTubeSignInService.instance().checkAuth();
            checkAccepted(WebApi.postSigned("comment/perform_comment_action",
                    PostDataHelper.createQueryTV("\"actions\":[\"" + action(channelId, postId, liked) + "\"]"), null));
            return liked;
        });
    }

    /** YouTube can refuse inside a 200 answer. */
    @VisibleForTesting
    static void checkAccepted(String json) throws IOException {
        Matcher status = Pattern.compile("\"status\"\\s*:\\s*\"(STATUS_\\w+)\"").matcher(json);
        while (status.find()) {
            if (!"STATUS_SUCCEEDED".equals(status.group(1))) {
                throw new IOException("like: " + status.group(1));
            }
        }
    }

    /** What the TV client's own like button on a post sends. */
    @VisibleForTesting
    static String action(String channelId, String postId, boolean liked) {
        return WebApi.percentEncoded(new WebApi.Proto().number(1, 5).string(3, postId).number(7, liked ? 0 : 1)
                .string(11, channelId).number(56, 2).base64());
    }
}
