package com.newtube.mobile.ui.channel;

import androidx.annotation.Nullable;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.youtubeapi.browse.v2.BrowseService2Wrapper;
import com.liskovsoft.youtubeapi.utils.UtilsService;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

import io.reactivex.rxjava3.core.Observable;

/**
 * NEWTUBE(channel-tabs): the four lists of a channel page, asked the way the website does. The TV
 * client answers every tab with the whole channel (Home's shelves, Shorts, other channels...), in
 * rows told apart only by their translated titles.
 */
final class ChannelTabs {
    /** In the order they show. */
    enum Tab {
        VIDEOS(1, "EgZ2aWRlb3PyBgQKAjoA"),
        LIVE(2, "EgdzdHJlYW1z8gYECgJ6AA%3D%3D"),
        PLAYLISTS(3, "EglwbGF5bGlzdHPyBgQKAkIA"),
        POSTS(4, "EgVwb3N0c_IGBAoCSgA%3D");

        /** Also the id of its group; other groups' ids are hash codes. */
        final int id;
        final String params;

        Tab(int id, String params) {
            this.id = id;
            this.params = params;
        }

        @Nullable
        static Tab byId(int id) {
            for (Tab tab : values()) {
                if (tab.id == id) {
                    return tab;
                }
            }
            return null;
        }

        /** Params start with the tab's name ("videos", in base64); what follows varies. */
        @Nullable
        static Tab byParams(String params) {
            for (Tab tab : values()) {
                if (params.startsWith(tab.params.substring(0, 9))) {
                    return tab;
                }
            }
            return null;
        }
    }

    private ChannelTabs() {
    }

    /** The first page; the answer continues like any other group. Not for {@link Tab#POSTS}. */
    static Observable<MediaGroup> load(String channelId, Tab tab, String title) {
        return RxHelper.fromCallable(() -> {
            String id = UtilsService.canonicalChannelId(channelId);
            List<MediaGroup> answer = id != null
                    ? BrowseService2Wrapper.INSTANCE.continueEmptyGroup(new TabGroup(id, tab.params, title)) : null;
            if (answer == null || answer.isEmpty() || answer.get(0) == null) {
                throw new IOException("no channel tab");
            }
            return answer.get(0);
        });
    }

    /** Names the tab to ask for. */
    private static final class TabGroup implements MediaGroup {
        private final String mChannelId;
        private final String mParams;
        private final String mTitle;

        TabGroup(String channelId, String params, String title) {
            mChannelId = channelId;
            mParams = params;
            mTitle = title;
        }

        @Override
        public int getType() {
            return TYPE_CHANNEL;
        }

        @Override
        public List<MediaItem> getMediaItems() {
            return Collections.emptyList();
        }

        @Override
        public String getTitle() {
            return mTitle;
        }

        @Override
        public String getChannelId() {
            return mChannelId;
        }

        @Override
        public String getParams() {
            return mParams;
        }

        @Override
        public String getReloadPageKey() {
            return null;
        }

        @Override
        public String getNextPageKey() {
            return null;
        }

        @Override
        public String getChannelUrl() {
            return null;
        }

        @Override
        public boolean isEmpty() {
            return true;
        }
    }
}
