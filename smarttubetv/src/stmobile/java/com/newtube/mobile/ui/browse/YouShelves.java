package com.newtube.mobile.ui.browse;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;
import com.newtube.mobile.ui.common.FeedCache;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import io.reactivex.rxjava3.core.Observable;
import io.reactivex.rxjava3.disposables.Disposable;

/**
 * NEWTUBE(you-shelves): the You tab's rows of cards, like YouTube's: the videos watched last and the
 * user's playlists. They come from the requests behind the History and Playlists sections, paint the
 * last known cards at once ({@link FeedCache}) and are refreshed each time the tab is shown. A row
 * without cards (signed out, section turned off, nothing there, failed) is not on the page.
 */
final class YouShelves {
    private static final String TAG = YouShelves.class.getSimpleName();
    private static final int MAX_CARDS = 20;
    /**
     * {@link FeedCache} keys of the rows. Not the sections' own: a row holds the first cards only,
     * and would cut short the section's snapshot, which its grid goes on paging from.
     */
    private static final int CACHE_HISTORY = -100;
    private static final int CACHE_PLAYLISTS = -101;

    interface Host {
        /** The section, or null when it is turned off. */
        @Nullable BrowseSection findSection(int sectionId);
        void openSection(int sectionId);
        void onSectionLongPressed(int sectionId);
        /** The cards the feeds would show of these. */
        List<Video> visibleItems(List<Video> videos);
        /** A row came or went. */
        void onShelvesChanged();
    }

    private final Activity mActivity;
    private final Host mHost;
    private final Shelf mHistory;
    private final Shelf mPlaylists;
    private Account mAccount;

    YouShelves(Activity activity, ViewGroup parent, Host host,
               VideoCardAdapter.OnVideoClickListener onClick, VideoCardAdapter.OnVideoLongClickListener onLongClick) {
        mActivity = activity;
        mHost = host;
        mAccount = MediaServiceManager.instance().getSelectedAccount();
        mHistory = new Shelf(parent, MediaGroup.TYPE_HISTORY, CACHE_HISTORY, R.string.mobile_you_watched, onClick, onLongClick);
        mPlaylists = new Shelf(parent, MediaGroup.TYPE_USER_PLAYLISTS, CACHE_PLAYLISTS, R.string.header_playlists, onClick, onLongClick);
    }

    /** The tab is on screen (again): show what is known and ask for the current cards. */
    void refresh() {
        Account account = MediaServiceManager.instance().getSelectedAccount();
        if (!Objects.equals(account, mAccount)) {
            mAccount = account;
            mHistory.clear();
            mPlaylists.clear();
        }
        mHistory.refresh();
        mPlaylists.refresh();
    }

    boolean hasPlaylists() {
        return mPlaylists.isShown();
    }

    /** Cards the user has just removed with their menu. */
    void remove(List<Video> videos) {
        mHistory.remove(videos);
        mPlaylists.remove(videos);
    }

    void cancel() {
        mHistory.cancel();
        mPlaylists.cancel();
    }

    private final class Shelf {
        private final int mSectionId;
        private final int mCacheId;
        private final View mRoot;
        private final RecyclerView mList;
        private final CardAdapter mCards;
        private List<Video> mVideos = new ArrayList<>();
        /** For the first paint only: later it may be out of date, or still the previous account's. */
        private boolean mSkipCache;
        @Nullable private Disposable mLoad;

        Shelf(ViewGroup parent, int sectionId, int cacheId, int titleRes,
              VideoCardAdapter.OnVideoClickListener onClick, VideoCardAdapter.OnVideoLongClickListener onLongClick) {
            mSectionId = sectionId;
            mCacheId = cacheId;
            mRoot = LayoutInflater.from(mActivity).inflate(R.layout.item_mobile_you_shelf, parent, false);
            parent.addView(mRoot);
            ((TextView) mRoot.findViewById(R.id.mobile_you_shelf_title)).setText(titleRes);
            View heading = mRoot.findViewById(R.id.mobile_you_shelf_heading);
            heading.setOnClickListener(v -> mHost.openSection(mSectionId));
            heading.setOnLongClickListener(v -> {
                mHost.onSectionLongPressed(mSectionId);
                return true;
            });
            mCards = new CardAdapter(sectionId == MediaGroup.TYPE_HISTORY, onClick, onLongClick);
            mList = mRoot.findViewById(R.id.mobile_you_shelf_list);
            mList.setLayoutManager(new LinearLayoutManager(mActivity, RecyclerView.HORIZONTAL, false));
            mList.setItemAnimator(null); // a refresh replaces the cards in place
            mList.setAdapter(mCards);
        }

        boolean isShown() {
            return mRoot.getVisibility() == View.VISIBLE;
        }

        void refresh() {
            BrowseSection section = mHost.findSection(mSectionId);
            if (mAccount == null || section == null || mSectionId == MediaGroup.TYPE_HISTORY
                    && GeneralData.instance(mActivity).getHistoryState() == GeneralData.HISTORY_DISABLED) {
                clear();
                return;
            }
            if (mVideos.isEmpty() && !mSkipCache) {
                List<Video> cached = FeedCache.getOrRestore(mCacheId);
                if (cached == null && canUseSectionCache()) {
                    cached = FeedCache.getOrRestore(mSectionId);
                }
                mSkipCache = true;
                if (cached != null) {
                    show(cached);
                }
            }
            if (mLoad != null && !mLoad.isDisposed()) {
                return;
            }
            mLoad = request().subscribe(
                    group -> {
                        // The section goes with the cards, as in the section's own grid: their menu asks for it.
                        List<Video> videos = firstOf(VideoGroup.from(group, section).getVideos());
                        show(videos);
                        FeedCache.put(mCacheId, videos);
                    },
                    error -> Log.e(TAG, "Section %s: %s", mSectionId, error.getMessage())); // the known cards stay
        }

        /** With the "rows" style the Playlists section holds the playlists' videos, not the playlists. */
        private boolean canUseSectionCache() {
            return mSectionId != MediaGroup.TYPE_USER_PLAYLISTS
                    || MainUIData.instance(mActivity).getPlaylistsStyle() == MainUIData.PLAYLISTS_STYLE_GRID;
        }

        private Observable<MediaGroup> request() {
            ContentService service = YouTubeServiceManager.instance().getContentService();
            return mSectionId == MediaGroup.TYPE_HISTORY ? service.getHistoryObserve() : service.getPlaylistsObserve();
        }

        private List<Video> firstOf(List<Video> videos) {
            List<Video> visible = mHost.visibleItems(videos);
            return visible.size() > MAX_CARDS ? new ArrayList<>(visible.subList(0, MAX_CARDS)) : visible;
        }

        private void show(List<Video> videos) {
            mVideos = firstOf(videos);
            boolean atStart = !mList.canScrollHorizontally(-1);
            mCards.submitList(new ArrayList<>(mVideos), () -> {
                if (atStart) {
                    mList.scrollToPosition(0); // a new first card would land off the edge
                }
            });
            boolean shown = !mVideos.isEmpty();
            if (shown != isShown()) {
                mRoot.setVisibility(shown ? View.VISIBLE : View.GONE);
                mHost.onShelvesChanged();
            }
        }

        void remove(List<Video> videos) {
            List<Video> left = new ArrayList<>(mVideos);
            if (left.removeAll(videos)) {
                show(left);
                FeedCache.put(mCacheId, left);
            }
        }

        void clear() {
            cancel();
            mSkipCache = true;
            show(new ArrayList<>());
        }

        void cancel() {
            if (mLoad != null) {
                mLoad.dispose();
                mLoad = null;
            }
        }
    }

    private static final class CardAdapter extends ListAdapter<Video, CardHolder> {
        private static final DiffUtil.ItemCallback<Video> DIFF = new DiffUtil.ItemCallback<Video>() {
            @Override
            public boolean areItemsTheSame(@NonNull Video oldItem, @NonNull Video newItem) {
                return oldItem.equals(newItem);
            }

            @Override
            public boolean areContentsTheSame(@NonNull Video oldItem, @NonNull Video newItem) {
                return oldItem == newItem; // as in VideoCardAdapter: equals() compares ids only
            }
        };

        private final boolean mShowsChannel;
        private final VideoCardAdapter.OnVideoClickListener mOnClick;
        private final VideoCardAdapter.OnVideoLongClickListener mOnLongClick;

        CardAdapter(boolean showsChannel, VideoCardAdapter.OnVideoClickListener onClick,
                    VideoCardAdapter.OnVideoLongClickListener onLongClick) {
            super(DIFF);
            mShowsChannel = showsChannel;
            mOnClick = onClick;
            mOnLongClick = onLongClick;
        }

        @NonNull
        @Override
        public CardHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new CardHolder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_mobile_you_card, parent, false), mOnClick);
        }

        @Override
        public void onBindViewHolder(@NonNull CardHolder holder, int position) {
            Video video = getItem(position);
            holder.bind(video, mOnLongClick);
            String author = video.getAuthor();
            if (mShowsChannel && author != null && !author.isEmpty()) {
                holder.mMeta.setText(author); // no room for the views and the age
            }
        }

        @Override
        public void onViewRecycled(@NonNull CardHolder holder) {
            holder.unbind();
        }
    }

    private static final class CardHolder extends VideoCardAdapter.VideoViewHolder {
        final TextView mMeta;

        CardHolder(View view, VideoCardAdapter.OnVideoClickListener onClick) {
            super(view, onClick);
            mMeta = view.findViewById(R.id.video_meta);
            // The list is as tall as the cards it has laid out: a short title first would cut off
            // the two-line ones scrolled in later.
            TextView title = view.findViewById(R.id.video_title);
            View text = view.findViewById(R.id.mobile_you_card_text);
            int slack = Math.round(8 * view.getResources().getDisplayMetrics().density);
            text.setMinimumHeight(text.getPaddingTop() + 2 * title.getLineHeight() + mMeta.getLineHeight() + slack);
        }
    }
}
