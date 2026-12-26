package com.newtube.mobile.ui.common;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.liskovsoft.sharedutils.mylogger.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLDecoder;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * NEWTUBE(channels-page): a channel's "@handle". The subscription list does not carry it, so each
 * channel shown is asked for once: its page's data cut down to that one field by a field mask
 * (~100 bytes instead of ~800 KB), without the account. Kept on disk for {@link #KEEP_MS}; not per
 * account. Main thread only, but for the requests.
 */
public final class ChannelHandles {
    private static final String TAG = ChannelHandles.class.getSimpleName();
    private static final String PREFS = "channel_handles";
    private static final String KEY_SINCE = "since";
    private static final long KEEP_MS = 30L * 24 * 60 * 60 * 1000;
    private static final long RETRY_AFTER_MS = 60_000;
    private static final String FIELD = "metadata.channelMetadataRenderer.vanityChannelUrl";

    public interface Listener {
        void onHandle(String channelId);
    }

    private static final Map<String, Long> sAskedAtMs = new HashMap<>();
    private static final Set<String> sWaiting = new HashSet<>();
    private static final Handler sMain = new Handler(Looper.getMainLooper());
    private static final ExecutorService sRequests = Executors.newFixedThreadPool(3, r -> {
        Thread thread = new Thread(r, "ChannelHandles");
        thread.setDaemon(true);
        return thread;
    });
    @Nullable private static SharedPreferences sPrefs;

    private ChannelHandles() {
    }

    private static SharedPreferences prefs(Context context) {
        if (sPrefs == null) {
            sPrefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            long now = System.currentTimeMillis();
            if (now - sPrefs.getLong(KEY_SINCE, 0) > KEEP_MS) { // a handle can be changed
                sPrefs.edit().clear().putLong(KEY_SINCE, now).apply();
            }
        }
        return sPrefs;
    }

    /** With its "@"; null while unknown. */
    @Nullable
    public static String get(Context context, @Nullable String channelId) {
        return channelId != null ? prefs(context).getString(channelId, null) : null;
    }

    /** Asks for a handle that is not known; {@code listener} hears only if one is found. */
    public static void request(Context context, @Nullable String channelId, Listener listener) {
        if (channelId == null || get(context, channelId) != null || sWaiting.contains(channelId)) {
            return;
        }
        long now = SystemClock.elapsedRealtime();
        Long askedAt = sAskedAtMs.get(channelId);
        if (askedAt != null && now - askedAt < RETRY_AFTER_MS) {
            return;
        }
        sAskedAtMs.put(channelId, now);
        sWaiting.add(channelId);
        sRequests.execute(() -> {
            String handle = null;
            try {
                handle = parse(WebApi.post("browse", "browseId", channelId, FIELD));
            } catch (IOException | JSONException | RuntimeException e) {
                Log.e(TAG, "handle: " + e.getMessage());
            }
            String found = handle;
            sMain.post(() -> {
                sWaiting.remove(channelId);
                if (found != null) {
                    prefs(context).edit().putString(channelId, found).apply();
                    listener.onHandle(channelId);
                }
            });
        });
    }

    /** "http://www.youtube.com/@name" -> "@name"; null for a channel without a handle. */
    @VisibleForTesting
    @Nullable
    static String parse(String json) throws JSONException, IOException {
        JSONObject channel = Json.at(new JSONObject(json), "metadata", "channelMetadataRenderer");
        String url = channel != null ? channel.optString("vanityChannelUrl") : "";
        int at = url.indexOf("/@");
        return at >= 0 ? URLDecoder.decode(url.substring(at + 1).replace("+", "%2B"), "UTF-8") : null;
    }
}
