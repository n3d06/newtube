package com.newtube.mobile.ui.common;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.reactivex.rxjava3.disposables.Disposable;

/**
 * NEWTUBE(channel-row): the channels in the row on top of Subscriptions. The feed's own response
 * hands over only their avatars, so names and new-video marks take a request of their own: sent
 * after the feed has arrived, at most every {@link #TTL_MS}. The last answer is kept on disk, so the
 * row is there with the first cards, and is dropped on an account change. Main thread only.
 */
public final class SubscribedChannels {
    private static final String TAG = SubscribedChannels.class.getSimpleName();
    private static final String PREFS = "subscribed_channels";
    private static final String KEY_CHANNELS = "channels";
    private static final long TTL_MS = 10 * 60 * 1000;

    public static final class Channel {
        /** Null when the avatar did not tell it; then {@link #source} opens the channel. */
        @Nullable public final String id;
        public final String name;
        @Nullable public final String avatarUrl;
        public final boolean hasNew;
        /** The service's own item; null for a channel read from disk. */
        @Nullable final Video source;

        Channel(@Nullable String id, String name, @Nullable String avatarUrl, boolean hasNew, @Nullable Video source) {
            this.id = id;
            this.name = name;
            this.avatarUrl = avatarUrl;
            this.hasNew = hasNew;
            this.source = source;
        }


        /** The same channel, however old either copy is. */
        public boolean isSame(@Nullable Channel other) {
            return other != null && (id != null ? id.equals(other.id) : other.id == null && name.equals(other.name));
        }

        /** The channel's own videos: by the service's item while there is one, else by its id. */
        public Video toFeed() {
            return source != null ? source : toVideo();
        }

        /** What to open: the channel's page by its id, else what the Channels section would open. */
        public Video toVideo() {
            if (id == null) {
                return source;
            }
            Video video = new Video();
            video.channelId = id;
            video.title = name;
            video.cardImageUrl = avatarUrl;
            return video;
        }
    }

    private static List<Channel> sChannels = Collections.emptyList();
    @Nullable private static SharedPreferences sPrefs;
    @Nullable private static Disposable sRequest;
    private static long sLoadedAtMs = -1;

    private SubscribedChannels() {
    }

    /** Reads the last known channels, once. */
    public static void init(Context context) {
        if (sPrefs == null) {
            sPrefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            restore(sPrefs.getString(KEY_CHANNELS, null));
        }
    }

    @VisibleForTesting
    public static void restore(@Nullable String json) {
        sChannels = fromJson(json);
    }

    @NonNull
    public static List<Channel> get() {
        return sChannels;
    }

    /** Another account: its channels are not these. */
    public static void clear() {
        cancel();
        sLoadedAtMs = -1;
        set(Collections.emptyList());
    }

    /** The next {@link #refreshIfOld} asks YouTube, however recent the last answer. */
    public static void expire() {
        sLoadedAtMs = -1;
    }

    /** {@code onChanged} runs once a new list is in; a failed request keeps the old one. */
    public static void refreshIfOld(Runnable onChanged) {
        long now = SystemClock.elapsedRealtime();
        if (sRequest != null && !sRequest.isDisposed() || sLoadedAtMs >= 0 && now - sLoadedAtMs < TTL_MS) {
            return;
        }
        sRequest = YouTubeServiceManager.instance().getContentService().getSubscribedChannelsObserve()
                .subscribe(group -> {
                    sRequest = null;
                    sLoadedAtMs = SystemClock.elapsedRealtime();
                    set(newFirst(fromGroup(group)));
                    onChanged.run();
                }, error -> {
                    sRequest = null;
                    Log.e(TAG, "subscribed channels: " + error.getMessage());
                });
    }

    public static void cancel() {
        if (sRequest != null) {
            sRequest.dispose();
            sRequest = null;
        }
    }

    /** Opened: its new videos are not news any more. */
    public static void markSeen(Channel seen) {
        List<Channel> channels = new ArrayList<>(sChannels);
        int index = channels.indexOf(seen);
        if (index >= 0 && seen.hasNew) {
            channels.set(index, new Channel(seen.id, seen.name, seen.avatarUrl, false, seen.source));
            set(channels);
        }
    }

    private static void set(List<Channel> channels) {
        sChannels = channels;
        if (sPrefs != null) {
            sPrefs.edit().putString(KEY_CHANNELS, toJson(channels)).apply();
        }
    }

    private static List<Channel> fromGroup(MediaGroup group) {
        Map<String, String> avatars = YouTubeServiceManager.instance().getContentService().getSubscribedChannelAvatars();
        return fromVideos(VideoGroup.from(group).getVideos(), avatars);
    }

    /**
     * The service's channel items carry no channel id, only a key to their uploads. The Subscriptions
     * response lists the same channels as id -> avatar, so the avatar names the channel.
     */
    static List<Channel> fromVideos(@Nullable List<Video> videos, @Nullable Map<String, String> avatarsById) {
        Map<String, String> idsByAvatar = new HashMap<>();
        if (avatarsById != null) {
            for (Map.Entry<String, String> entry : avatarsById.entrySet()) {
                String avatar = ChannelAvatars.sized(entry.getValue(), 1);
                // Two channels on one picture (YouTube's default ones): it names neither.
                idsByAvatar.put(avatar, idsByAvatar.containsKey(avatar) ? null : entry.getKey());
            }
        }
        List<Channel> channels = new ArrayList<>();
        if (videos != null) {
            for (Video video : videos) {
                String name = video.getTitle();
                if (name == null || name.isEmpty()) {
                    continue;
                }
                String avatar = video.cardImageUrl;
                String id = video.channelId != null ? video.channelId : idsByAvatar.get(ChannelAvatars.sized(avatar, 1));
                channels.add(new Channel(id, name, avatar, video.hasNewContent, video));
            }
        }
        return channels;
    }

    /** Channels with new videos lead; otherwise YouTube's own order. */
    static List<Channel> newFirst(List<Channel> channels) {
        List<Channel> sorted = new ArrayList<>(channels);
        Collections.sort(sorted, (a, b) -> Boolean.compare(b.hasNew, a.hasNew)); // stable
        return sorted;
    }

    static String toJson(List<Channel> channels) {
        JSONArray array = new JSONArray();
        for (Channel channel : channels) {
            if (channel.id == null) {
                continue; // its key does not outlive the process
            }
            try {
                array.put(new JSONObject().put("id", channel.id).put("name", channel.name)
                        .putOpt("avatar", channel.avatarUrl).put("new", channel.hasNew));
            } catch (JSONException e) {
                Log.e(TAG, e.getMessage());
            }
        }
        return array.toString();
    }

    static List<Channel> fromJson(@Nullable String json) {
        List<Channel> channels = new ArrayList<>();
        if (json == null) {
            return channels;
        }
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                channels.add(new Channel(item.getString("id"), item.getString("name"),
                        item.has("avatar") ? item.getString("avatar") : null, item.optBoolean("new"), null));
            }
        } catch (JSONException e) {
            Log.e(TAG, e.getMessage());
            channels.clear();
        }
        return channels;
    }
}
