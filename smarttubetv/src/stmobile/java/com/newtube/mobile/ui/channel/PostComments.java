package com.newtube.mobile.ui.channel;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.liskovsoft.mediaserviceinterfaces.CommentsService;
import com.liskovsoft.mediaserviceinterfaces.data.CommentGroup;
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.newtube.mobile.ui.common.Json;
import com.newtube.mobile.ui.common.WebApi;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.reactivex.rxjava3.core.Observable;

/**
 * NEWTUBE(channel-tabs): the comments of a channel's post, for the comments panel. The TV client,
 * which the service asks, has none, so they are the website's, read without the account: nothing
 * can be written here.
 */
final class PostComments implements CommentsService {
    private static final String FIELDS = "onResponseReceivedEndpoints("
            + "reloadContinuationItemsCommand.continuationItems(commentThreadRenderer,commentViewModel,continuationItemRenderer),"
            + "appendContinuationItemsAction.continuationItems(commentThreadRenderer,commentViewModel,continuationItemRenderer)),"
            + "frameworkUpdates.entityBatchUpdate.mutations.payload.commentEntityPayload";

    /** Where a post's comments start, for {@link #getCommentsObserve}. */
    static String key(String channelId, String postId, boolean newest) {
        WebApi.Proto order = new WebApi.Proto().number(6, newest ? 1 : 0).number(15, 2).number(25, 0)
                .string(29, postId).string(30, channelId);
        WebApi.Proto comments = new WebApi.Proto().string(2, "posts")
                .message(53, new WebApi.Proto().message(4, order).number(7, 1).string(8, "comments-section"));
        WebApi.Proto page = new WebApi.Proto().string(2, "FEcomment_post_detail_page_web_top_level")
                .string(3, comments.base64Url());
        return WebApi.percentEncoded(new WebApi.Proto().message(80226972, page).base64Url());
    }

    @Override
    public Observable<CommentGroup> getCommentsObserve(String key) {
        return RxHelper.fromCallable(() -> parse(WebApi.post("browse", "continuation", key, FIELDS)));
    }

    @VisibleForTesting
    static CommentGroup parse(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        // The rows only name their comments; the words come beside them.
        Map<String, JSONObject> entities = new HashMap<>();
        JSONArray mutations = Json.array(Json.at(root, "frameworkUpdates", "entityBatchUpdate"), "mutations");
        for (int i = 0; i < mutations.length(); i++) {
            JSONObject entity = Json.at(mutations.optJSONObject(i), "payload", "commentEntityPayload");
            if (entity != null) {
                entities.put(entity.optString("key"), entity);
            }
        }
        List<CommentItem> comments = new ArrayList<>();
        String next = null;
        JSONArray received = Json.array(root, "onResponseReceivedEndpoints");
        for (int i = 0; i < received.length(); i++) {
            JSONObject command = Json.at(received.optJSONObject(i), "reloadContinuationItemsCommand");
            if (command == null) {
                command = Json.at(received.optJSONObject(i), "appendContinuationItemsAction");
            }
            JSONArray items = Json.array(command, "continuationItems");
            for (int j = 0; j < items.length(); j++) {
                JSONObject item = items.optJSONObject(j);
                JSONObject thread = Json.at(item, "commentThreadRenderer");
                JSONObject row = thread != null ? Json.at(thread, "commentViewModel", "commentViewModel")
                        : Json.at(item, "commentViewModel"); // a reply
                JSONObject entity = row != null ? entities.get(row.optString("commentKey")) : null;
                if (entity != null) {
                    comments.add(new Comment(row, entity, Json.at(thread, "replies", "commentRepliesRenderer")));
                } else if (Json.at(item, "continuationItemRenderer") != null) {
                    next = token(item);
                }
            }
        }
        return new Page(comments, next);
    }

    /** More of a list loads by itself; more replies hang on a button. */
    @Nullable
    private static String token(@Nullable JSONObject item) {
        JSONObject renderer = Json.at(item, "continuationItemRenderer");
        JSONObject command = Json.at(renderer, "continuationEndpoint", "continuationCommand");
        if (command == null) {
            command = Json.at(renderer, "button", "buttonRenderer", "command", "continuationCommand");
        }
        return command != null ? command.optString("token", null) : null;
    }

    private static final class Page implements CommentGroup {
        private final List<CommentItem> mComments;
        @Nullable private final String mNext;

        Page(List<CommentItem> comments, @Nullable String next) {
            mComments = comments;
            mNext = next;
        }

        @Override
        public List<CommentItem> getComments() {
            return mComments;
        }

        @Nullable
        @Override
        public String getNextCommentsKey() {
            return mNext;
        }
    }

    private static final class Comment implements CommentItem {
        private final String mId;
        private final String mMessage;
        private final String mAuthor;
        @Nullable private final String mPhoto;
        private final String mTime;
        private final String mLikes;
        @Nullable private final String mPinned;
        @Nullable private final String mRepliesKey;
        @Nullable private final String mReplyCount;
        @Nullable private final List<Span> mSpans;

        Comment(JSONObject row, JSONObject entity, @Nullable JSONObject replies) {
            JSONObject properties = Json.at(entity, "properties");
            JSONObject content = Json.at(properties, "content");
            JSONObject author = Json.at(entity, "author");
            JSONObject toolbar = Json.at(entity, "toolbar");
            mId = string(properties, "commentId");
            mMessage = string(content, "content");
            mAuthor = string(author, "displayName");
            mPhoto = author != null ? author.optString("avatarThumbnailUrl", null) : null;
            mTime = string(properties, "publishedTime");
            mLikes = string(toolbar, "likeCountNotliked").trim();
            mPinned = row.optString("pinnedText", null);
            mRepliesKey = token(Json.array(replies, "contents").optJSONObject(0));
            String label = Json.text(Json.at(replies, "viewReplies", "buttonRenderer"), "text");
            mReplyCount = label.isEmpty() ? null : label;
            mSpans = spans(content, mMessage.length());
        }

        private static String string(@Nullable JSONObject node, String name) {
            return node != null ? node.optString(name) : "";
        }

        @Nullable
        private static List<Span> spans(@Nullable JSONObject content, int length) {
            List<Span> spans = new ArrayList<>();
            JSONArray styles = Json.array(content, "styleRuns");
            for (int i = 0; i < styles.length(); i++) {
                JSONObject run = styles.optJSONObject(i);
                String weight = string(run, "weightLabel");
                if (weight.equals("FONT_WEIGHT_MEDIUM") || weight.equals("FONT_WEIGHT_BOLD")) {
                    add(spans, run, length, true, null, null, -1);
                }
            }
            JSONArray links = Json.array(content, "commandRuns");
            for (int i = 0; i < links.length(); i++) {
                JSONObject run = links.optJSONObject(i);
                JSONObject command = Json.at(run, "onTap", "innertubeCommand");
                JSONObject watch = Json.at(command, "watchEndpoint");
                if (watch != null && watch.has("videoId")) {
                    add(spans, run, length, false, null, watch.optString("videoId"), watch.optInt("startTimeSeconds", -1));
                } else {
                    String url = ChannelPost.url(command);
                    if (url != null) {
                        add(spans, run, length, false, url, null, -1);
                    }
                }
            }
            return spans.isEmpty() ? null : spans;
        }

        private static void add(List<Span> spans, JSONObject run, int length, boolean bold, @Nullable String url,
                @Nullable String videoId, int startTimeSeconds) {
            int start = run.optInt("startIndex");
            int end = Math.min(length, start + run.optInt("length"));
            if (start >= 0 && start < end) {
                spans.add(new Span(start, end, bold, url, videoId, startTimeSeconds));
            }
        }

        @Override
        public String getId() {
            return mId;
        }

        @Override
        public String getMessage() {
            return mMessage;
        }

        @Override
        public String getAuthorName() {
            return mAuthor;
        }

        @Nullable
        @Override
        public String getAuthorPhoto() {
            return mPhoto;
        }

        @Override
        public String getPublishedDate() {
            return mTime;
        }

        @Nullable
        @Override
        public String getNestedCommentsKey() {
            return mRepliesKey;
        }

        @Override
        public boolean isLiked() {
            return false; // read without the account
        }

        @Override
        public String getLikeCount() {
            return mLikes;
        }

        @Nullable
        @Override
        public String getReplyCount() {
            return mReplyCount;
        }

        @Override
        public boolean isEmpty() {
            return mReplyCount == null || mRepliesKey == null; // as the service's own: no replies
        }

        @Nullable
        @Override
        public String getPinnedLabel() {
            return mPinned;
        }

        @Nullable
        @Override
        public List<Span> getMessageSpans() {
            return mSpans;
        }
    }

    @Override
    public Observable<Void> toggleLikeObserve(String key) {
        return readOnly();
    }

    @Override
    public Observable<Void> toggleDislikeObserve(String key) {
        return readOnly();
    }

    @Override
    public Observable<CommentItem> createCommentObserve(String videoId, String commentText) {
        return readOnly();
    }

    @Override
    public Observable<CommentItem> createReplyObserve(String videoId, String parentCommentId, String commentText) {
        return readOnly();
    }

    @Override
    public Observable<Void> deleteCommentObserve(String videoId, String commentId) {
        return readOnly();
    }

    private static <T> Observable<T> readOnly() {
        return Observable.error(new UnsupportedOperationException("a post's comments are only read"));
    }
}
