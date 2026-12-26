package com.newtube.mobile.ui.channel;

import android.util.LruCache;

import androidx.annotation.Nullable;

import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.youtubeapi.utils.UtilsService;
import com.newtube.mobile.ui.common.Json;
import com.newtube.mobile.ui.common.WebApi;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import io.reactivex.rxjava3.core.Observable;

/**
 * NEWTUBE(channel-header): what stands over a channel's tabs on YouTube. The TV client's channel page,
 * which the rows come from, has none of it, so it is one request of its own: the website's channel
 * page cut to its header (~38 KB before compression, ~0.5 s), without the account.
 */
final class ChannelHeader {
    private static final String FIELDS = "header.pageHeaderRenderer,metadata.channelMetadataRenderer.title,"
            + "metadata.channelMetadataRenderer.description,metadata.channelMetadataRenderer.externalId,"
            + "contents.twoColumnBrowseResultsRenderer.tabs.tabRenderer(title,endpoint.browseEndpoint.params)";
    /**
     * The middle 1546 x 423 of a 2560 x 1440 banner, which is what YouTube shows on phones; the
     * address in the answer cuts out a strip for wide windows.
     */
    private static final String BANNER_OPTIONS = "=w1080-fcrop64=1,32b75a57cd48a5a8-k-c0xffffffff-no-nd-rj";
    private static final LruCache<String, ChannelHeader> sCache = new LruCache<>(40);

    /** The channel's UC id, also when it was asked for by its handle. */
    final String id;
    final String name;
    final boolean verified;
    @Nullable final String handle;
    /** "835K subscribers • 3.4K videos", in the app's language. */
    final String stats;
    final String description;
    @Nullable final String avatarUrl;
    @Nullable final String bannerUrl;
    /** The lists this channel has, with YouTube's names for them. */
    final Map<ChannelTabs.Tab, String> tabs = new EnumMap<>(ChannelTabs.Tab.class);

    private ChannelHeader(String id, String name, boolean verified, @Nullable String handle, String stats,
            String description, @Nullable String avatarUrl, @Nullable String bannerUrl) {
        this.id = id;
        this.name = name;
        this.verified = verified;
        this.handle = handle;
        this.stats = stats;
        this.description = description;
        this.avatarUrl = avatarUrl;
        this.bannerUrl = bannerUrl;
    }

    /** From an earlier visit in this run. */
    @Nullable
    static ChannelHeader cached(String channelId) {
        return sCache.get(channelId);
    }

    /** {@code channelId}: a UC id or a "@handle". */
    static Observable<ChannelHeader> load(String channelId) {
        return RxHelper.fromCallable(() -> {
            String id = UtilsService.canonicalChannelId(channelId);
            if (id == null) {
                throw new IOException("no such channel");
            }
            ChannelHeader header = parse(WebApi.post("browse", "browseId", id, FIELDS));
            if (header == null) {
                throw new IOException("no channel header");
            }
            sCache.put(channelId, header);
            return header;
        });
    }

    /** Null for a page that is not a usual channel (a topic, a playlist). */
    @Nullable
    static ChannelHeader parse(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        JSONObject page = Json.at(root, "header", "pageHeaderRenderer", "content", "pageHeaderViewModel");
        JSONObject about = Json.at(root, "metadata", "channelMetadataRenderer");
        if (page == null || about == null) {
            return null;
        }
        JSONObject title = Json.at(page, "title", "dynamicTextViewModel", "text");
        String name = title != null ? title.optString("content") : "";
        // The mark is a picture at the end of the name: a check, or a note for an artist.
        boolean verified = title != null && title.has("attachmentRuns");
        String handle = null;
        List<String> stats = new ArrayList<>();
        JSONArray rows = Json.array(Json.at(page, "metadata", "contentMetadataViewModel"), "metadataRows");
        for (int i = 0; i < rows.length(); i++) {
            JSONArray parts = Json.array(rows.optJSONObject(i), "metadataParts");
            for (int j = 0; j < parts.length(); j++) {
                JSONObject text = Json.at(parts.optJSONObject(j), "text");
                String content = text != null ? text.optString("content").trim() : "";
                if (content.startsWith("@") && handle == null) {
                    handle = content;
                } else if (!content.isEmpty()) {
                    stats.add(content);
                }
            }
        }
        String banner = Json.lastUrl(Json.at(page, "banner", "imageBannerViewModel", "image"), "sources");
        int options = banner != null ? banner.indexOf('=') : -1;
        ChannelHeader header = new ChannelHeader(about.optString("externalId"),
                name.isEmpty() ? about.optString("title") : name, verified, handle, join(stats),
                about.optString("description").trim(),
                Json.lastUrl(Json.at(page, "image", "decoratedAvatarViewModel", "avatar", "avatarViewModel", "image"), "sources"),
                options > 0 ? banner.substring(0, options) + BANNER_OPTIONS : banner);
        JSONArray tabs = Json.array(Json.at(root, "contents", "twoColumnBrowseResultsRenderer"), "tabs");
        for (int i = 0; i < tabs.length(); i++) {
            JSONObject tab = Json.at(tabs.optJSONObject(i), "tabRenderer");
            JSONObject endpoint = Json.at(tab, "endpoint", "browseEndpoint");
            ChannelTabs.Tab known = endpoint != null ? ChannelTabs.Tab.byParams(endpoint.optString("params")) : null;
            if (known != null) {
                header.tabs.put(known, tab.optString("title"));
            }
        }
        return header;
    }

    private static String join(List<String> parts) {
        StringBuilder joined = new StringBuilder();
        for (String part : parts) {
            joined.append(joined.length() > 0 ? " • " : "").append(part);
        }
        return joined.toString();
    }
}
