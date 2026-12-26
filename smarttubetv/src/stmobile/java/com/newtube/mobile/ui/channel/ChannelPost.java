package com.newtube.mobile.ui.channel;

import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.ClickableSpan;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.youtubeapi.utils.UtilsService;
import com.newtube.mobile.ui.common.Json;
import com.newtube.mobile.ui.common.Links;
import com.newtube.mobile.ui.common.WebApi;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import io.reactivex.rxjava3.core.Observable;

/** NEWTUBE(channel-tabs): one post of a channel's Posts tab, read without the account. */
final class ChannelPost {
    private static final String FIELDS =
            "contents.twoColumnBrowseResultsRenderer.tabs.tabRenderer.content,onResponseReceivedEndpoints";

    static final class Page {
        final List<ChannelPost> posts = new ArrayList<>();
        @Nullable String next;
    }

    static final class Image {
        final String url;
        /** Width over height; 0 when unknown. */
        final float ratio;

        Image(String url, float ratio) {
            this.url = url;
            this.ratio = ratio;
        }
    }

    String id = "";
    /** Whose post it is; {@code ""} when the answer does not say. */
    String channelId = "";
    String author = "";
    @Nullable String avatarUrl;
    String time = "";
    CharSequence text = "";
    final List<Image> images = new ArrayList<>();
    /** The video or playlist the post shows. */
    @Nullable Video video;
    /** A poll's or a quiz's answers; voting needs the website. */
    final List<String> choices = new ArrayList<>();
    String votes = "";
    /** By the account ({@link PostLikes}): the page itself is read without it. */
    boolean liked;
    String likes = "";
    String comments = "";

    /** {@code next}: from the page before; null for the first. */
    static Observable<Page> load(String channelId, @Nullable String next) {
        return RxHelper.fromCallable(() -> {
            String id = UtilsService.canonicalChannelId(channelId);
            if (id == null) {
                throw new IOException("no such channel");
            }
            JSONObject body = new JSONObject();
            if (next != null) {
                body.put("continuation", next);
            } else {
                body.put("browseId", id).put("params", ChannelTabs.Tab.POSTS.params);
            }
            Page page = parse(WebApi.post("browse", body, FIELDS));
            for (ChannelPost post : page.posts) {
                post.channelId = post.channelId.isEmpty() ? id : post.channelId;
            }
            return page;
        });
    }

    static Page parse(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        Page page = new Page();
        JSONArray tabs = Json.array(Json.at(root, "contents", "twoColumnBrowseResultsRenderer"), "tabs");
        for (int i = 0; i < tabs.length(); i++) {
            JSONArray sections = Json.array(Json.at(tabs.optJSONObject(i), "tabRenderer", "content", "sectionListRenderer"), "contents");
            for (int j = 0; j < sections.length(); j++) {
                addItems(page, Json.array(Json.at(sections.optJSONObject(j), "itemSectionRenderer"), "contents"));
            }
        }
        JSONArray received = Json.array(root, "onResponseReceivedEndpoints");
        for (int i = 0; i < received.length(); i++) {
            addItems(page, Json.array(Json.at(received.optJSONObject(i), "appendContinuationItemsAction"), "continuationItems"));
        }
        return page;
    }

    private static void addItems(Page page, JSONArray items) {
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            JSONObject post = Json.at(item, "backstagePostThreadRenderer", "post");
            JSONObject command = Json.at(item, "continuationItemRenderer", "continuationEndpoint", "continuationCommand");
            if (post != null) {
                JSONObject own = Json.at(post, "backstagePostRenderer");
                JSONObject shared = Json.at(post, "sharedPostRenderer");
                if (own != null) {
                    page.posts.add(read(own));
                } else if (shared != null) {
                    page.posts.add(readShared(shared));
                }
            } else if (command != null) {
                page.next = command.optString("token", null);
            }
        }
    }

    private static ChannelPost read(JSONObject json) {
        ChannelPost post = new ChannelPost();
        readOwner(post, json, "authorEndpoint");
        post.author = Json.text(json, "authorText");
        post.avatarUrl = Json.lastUrl(Json.at(json, "authorThumbnail"), "thumbnails");
        post.time = Json.text(json, "publishedTimeText");
        post.text = text(json, "contentText");
        JSONObject attachment = Json.at(json, "backstageAttachment");
        if (attachment == null) {
            return post;
        }
        addImage(post, Json.at(attachment, "backstageImageRenderer"));
        JSONArray images = Json.array(Json.at(attachment, "postMultiImageRenderer"), "images");
        for (int i = 0; i < images.length(); i++) {
            addImage(post, Json.at(images.optJSONObject(i), "backstageImageRenderer"));
        }
        JSONObject poll = Json.at(attachment, "pollRenderer");
        poll = poll != null ? poll : Json.at(attachment, "quizRenderer");
        JSONArray choices = Json.array(poll, "choices");
        for (int i = 0; i < choices.length(); i++) {
            post.choices.add(Json.text(choices.optJSONObject(i), "text"));
        }
        post.votes = Json.text(poll, "totalVotes");
        post.video = video(Json.at(attachment, "videoRenderer"));
        if (post.video == null) {
            post.video = playlist(Json.at(attachment, "playlistRenderer"));
        }
        return post;
    }

    /** What its buttons act on, and their counts. */
    private static void readOwner(ChannelPost post, JSONObject json, String endpoint) {
        JSONObject channel = Json.at(json, endpoint, "browseEndpoint");
        post.id = json.optString("postId");
        post.channelId = channel != null ? channel.optString("browseId") : "";
        post.likes = Json.text(json, "voteCount");
        post.comments = Json.text(Json.at(json, "actionButtons", "commentActionButtonsRenderer", "replyButton",
                "buttonRenderer"), "text");
    }

    /** Another channel's post, passed on with a few words. */
    private static ChannelPost readShared(JSONObject json) {
        JSONObject original = Json.at(json, "originalPost", "backstagePostRenderer");
        ChannelPost post = original != null ? read(original) : new ChannelPost();
        SpannableStringBuilder text = new SpannableStringBuilder(text(json, "content"));
        if (original != null) {
            text.append(text.length() > 0 ? "\n\n" : "").append(post.author).append("\n").append(post.text);
        }
        readOwner(post, json, "endpoint");
        post.text = text;
        post.author = Json.text(json, "displayName");
        post.avatarUrl = Json.lastUrl(Json.at(json, "thumbnail"), "thumbnails");
        post.time = Json.text(json, "publishedTimeText");
        return post;
    }

    private static void addImage(ChannelPost post, @Nullable JSONObject renderer) {
        JSONArray sizes = Json.array(Json.at(renderer, "image"), "thumbnails");
        JSONObject largest = sizes.optJSONObject(sizes.length() - 1);
        String url = Json.lastUrl(Json.at(renderer, "image"), "thumbnails");
        if (url != null) {
            int height = largest.optInt("height");
            post.images.add(new Image(url, height > 0 ? largest.optInt("width") / (float) height : 0));
        }
    }

    @Nullable
    private static Video video(@Nullable JSONObject json) {
        if (json == null || !json.has("videoId")) {
            return null; // a removed video keeps an empty frame
        }
        Video video = new Video();
        video.videoId = json.optString("videoId");
        video.title = Json.text(json, "title");
        video.author = Json.text(json, "ownerText");
        video.badge = Json.text(json, "lengthText");
        String views = Json.text(json, "viewCountText");
        String time = Json.text(json, "publishedTimeText");
        video.secondTitle = views.isEmpty() || time.isEmpty() ? views + time : views + " • " + time;
        video.cardImageUrl = Json.lastUrl(Json.at(json, "thumbnail"), "thumbnails");
        return video;
    }

    @Nullable
    private static Video playlist(@Nullable JSONObject json) {
        if (json == null || !json.has("playlistId")) {
            return null;
        }
        Video video = new Video();
        video.playlistId = json.optString("playlistId");
        video.title = Json.text(json, "title");
        video.secondTitle = Json.text(json, "shortBylineText");
        video.badge = json.optString("videoCount");
        video.cardImageUrl = Json.lastUrl(Json.array(json, "thumbnails").optJSONObject(0), "thumbnails");
        return video;
    }

    /** {"simpleText"} or {"runs"}, whose links stay tappable. */
    private static CharSequence text(@Nullable JSONObject parent, String name) {
        JSONObject text = Json.at(parent, name);
        if (text == null) {
            return "";
        }
        if (text.has("simpleText")) {
            return text.optString("simpleText");
        }
        SpannableStringBuilder joined = new SpannableStringBuilder();
        JSONArray runs = Json.array(text, "runs");
        for (int i = 0; i < runs.length(); i++) {
            JSONObject run = runs.optJSONObject(i);
            int start = joined.length();
            joined.append(run.optString("text"));
            String url = url(Json.at(run, "navigationEndpoint"));
            if (url != null && joined.length() > start) {
                joined.setSpan(new Link(url), start, joined.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        return joined;
    }

    /** The address an endpoint leads to. */
    @Nullable
    static String url(@Nullable JSONObject endpoint) {
        JSONObject outside = Json.at(endpoint, "urlEndpoint");
        if (outside != null) {
            return outside.optString("url", null);
        }
        JSONObject page = Json.at(endpoint, "commandMetadata", "webCommandMetadata");
        String path = page != null ? page.optString("url") : "";
        return path.startsWith("/") ? "https://www.youtube.com" + path : null;
    }

    static final class Link extends ClickableSpan {
        final String url;

        Link(String url) {
            this.url = url;
        }

        @Override
        public void onClick(@NonNull View widget) {
            Links.open(widget.getContext(), url);
        }

        @Override
        public void updateDrawState(@NonNull TextPaint paint) {
            paint.setColor(paint.linkColor);
        }
    }
}
