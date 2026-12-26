package com.newtube.mobile.ui.channel;

import android.app.Activity;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ImageSpan;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.SuggestionsController;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;
import com.newtube.mobile.ui.browse.ChannelBellSheet;
import com.newtube.mobile.ui.common.ChannelAvatars;
import com.newtube.mobile.ui.common.ChannelHandles;
import com.newtube.mobile.ui.common.SubscribedChannels;
import com.newtube.mobile.ui.common.SubscribedChannels.Channel;
import com.newtube.mobile.ui.playback.DescriptionSheet;

import io.reactivex.rxjava3.disposables.Disposable;

/**
 * NEWTUBE(channel-header): fills mobile_channel_header.xml. The name, avatar and handle the app
 * already knows show at once; {@link ChannelHeader} brings the rest.
 */
final class ChannelHeaderView {
    private static final String TAG = ChannelHeaderView.class.getSimpleName();

    interface Listener {
        void onChannelName(String name);

        /** The request ended: see {@link #getHeader()} and {@link #isFailed()}. */
        void onHeaderAnswer();

        /** Subscribe shows what YouTube says, not a guess. */
        void onSubscriptionKnown();
    }

    private final Activity mActivity;
    private final View mRoot;
    private final Listener mListener;
    private final View mBannerFrame;
    private final ImageView mBanner;
    private final ImageView mAvatar;
    private final TextView mName;
    private final TextView mHandle;
    private final TextView mStats;
    private final TextView mAbout;
    private final View mSubscribe;
    private final TextView mSubscribeLabel;
    private final ImageView mBell;
    private final View mChevron;
    private final ChannelBellSheet mBellSheet;

    @Nullable private String mChannelId;
    @Nullable private ChannelHeader mHeader;
    @Nullable private Disposable mRequest;
    private boolean mFailed;
    /** Null until its UC id is known. */
    @Nullable private Channel mChannel;
    private boolean mSubscribed;
    /** The person changed it on this page: an answer asked for earlier is out of date. */
    private boolean mTouched;
    private boolean mSubscriptionKnown;

    ChannelHeaderView(Activity activity, View root, Listener listener) {
        mActivity = activity;
        SubscribedChannels.init(activity);
        mRoot = root;
        mListener = listener;
        mBannerFrame = root.findViewById(R.id.channel_header_banner_frame);
        mBanner = root.findViewById(R.id.channel_header_banner);
        mAvatar = root.findViewById(R.id.channel_header_avatar);
        mName = root.findViewById(R.id.channel_header_name);
        mHandle = root.findViewById(R.id.channel_header_handle);
        mStats = root.findViewById(R.id.channel_header_stats);
        mAbout = root.findViewById(R.id.channel_header_about);
        mSubscribe = root.findViewById(R.id.channel_header_subscribe);
        mSubscribeLabel = root.findViewById(R.id.channel_header_subscribe_label);
        mBell = root.findViewById(R.id.channel_header_bell);
        mChevron = root.findViewById(R.id.channel_header_chevron);
        mAbout.setOnClickListener(v -> openAbout());
        mSubscribe.setOnClickListener(v -> onSubscribeTapped());
        mBellSheet = new ChannelBellSheet(activity, new ChannelBellSheet.Listener() {
            @Override
            public void onBellChanged(Channel channel) {
                if (channel.isSame(mChannel)) {
                    showSubscribe();
                }
            }

            @Override
            public void onSubscription(Channel channel, boolean subscribed) {
                if (!channel.isSame(mChannel)) {
                    return;
                }
                if (!mTouched && subscribed != mSubscribed) {
                    apply(channel, subscribed); // also remembered for the next visit
                }
                mSubscriptionKnown = true;
                mListener.onSubscriptionKnown();
            }

            @Override
            public void onUnsubscribe(Channel channel) {
                setSubscribed(channel, false);
            }
        });
        mRoot.setVisibility(View.GONE);
    }

    boolean isShown() {
        return mRoot.getVisibility() == View.VISIBLE;
    }

    @Nullable
    ChannelHeader getHeader() {
        return mHeader;
    }

    /** Nothing in it will change by itself any more. */
    boolean isComplete() {
        return mFailed || mHeader != null && mSubscriptionKnown;
    }

    boolean isFailed() {
        return mFailed;
    }

    @Nullable
    String getChannelId() {
        return mChannelId;
    }

    /** After a failure: the next {@link #show} asks again. */
    void retry() {
        if (mFailed) {
            release();
        }
    }

    /** Whether it is another channel than before. Safe to call again for the same one. A null or odd id (a topic, a playlist) has no header. */
    boolean show(@Nullable String channelId, @Nullable String name, @Nullable Video card) {
        boolean channel = channelId != null && (channelId.startsWith("UC") || channelId.startsWith("@"));
        if (TextUtils.equals(channel ? channelId : null, mChannelId)) {
            return false;
        }
        release();
        mChannelId = channel ? channelId : null;
        mHeader = null;
        mFailed = false;
        mSubscriptionKnown = false;
        mChannel = null;
        mRoot.setVisibility(channel ? View.VISIBLE : View.GONE);
        if (!channel) {
            return true;
        }

        mBannerFrame.setVisibility(View.VISIBLE);
        mBanner.setImageDrawable(null);
        mAbout.setVisibility(View.GONE);
        mSubscribe.setVisibility(View.INVISIBLE);
        mName.setText(name);
        mHandle.setText(channelId.startsWith("@") ? channelId : ChannelHandles.get(mActivity, channelId));
        mStats.setText(null);
        String avatar = card != null ? ChannelAvatars.get(card) : null;
        Channel known = SubscribedChannels.find(channelId);
        loadAvatar(avatar == null && known != null ? known.avatarUrl : avatar);
        if (channelId.startsWith("UC")) {
            setChannel(channelId, name, avatar);
        }

        ChannelHeader cached = ChannelHeader.cached(channelId);
        if (cached != null) {
            bind(cached);
            return true;
        }
        mRequest = ChannelHeader.load(channelId).subscribe(header -> {
            bind(header);
            mListener.onHeaderAnswer();
        }, error -> {
            Log.e(TAG, "header: " + error.getMessage());
            mBannerFrame.setVisibility(View.GONE);
            mFailed = true;
            mListener.onHeaderAnswer();
        });
        return true;
    }

    void release() {
        RxHelper.disposeActions(mRequest);
        mRequest = null;
        mChannelId = null;
        mBellSheet.dismiss();
    }

    private void bind(ChannelHeader header) {
        mHeader = header;
        mName.setText(header.verified ? withMark(header.name) : header.name);
        mListener.onChannelName(header.name);
        mHandle.setText(header.handle);
        mStats.setText(header.stats);
        mAbout.setVisibility(header.description.isEmpty() ? View.GONE : View.VISIBLE);
        mAbout.setText(header.description.replaceAll("\\s+", " "));
        loadAvatar(header.avatarUrl);
        mBannerFrame.setVisibility(header.bannerUrl != null ? View.VISIBLE : View.GONE);
        if (header.bannerUrl != null) {
            Glide.with(mActivity.getApplicationContext()).load(header.bannerUrl).into(mBanner);
        }
        if (mChannel == null || TextUtils.isEmpty(mChannel.name)) {
            setChannel(header.id, header.name, header.avatarUrl);
        }
    }

    private void loadAvatar(@Nullable String url) {
        Glide.with(mActivity.getApplicationContext())
                .load(ChannelAvatars.sized(url, mAvatar.getLayoutParams().width))
                .circleCrop()
                .placeholder(mAvatar.getDrawable() != null && mHeader != null ? mAvatar.getDrawable()
                        : ContextCompat.getDrawable(mActivity, R.drawable.bg_card_avatar_placeholder))
                .error(R.drawable.bg_card_avatar_placeholder)
                .into(mAvatar);
    }

    private CharSequence withMark(String name) {
        Drawable mark = ContextCompat.getDrawable(mActivity, R.drawable.ic_channel_verified).mutate();
        int size = Math.round(mName.getTextSize() * 0.75f);
        mark.setBounds(0, 0, size, size);
        mark.setTint(ContextCompat.getColor(mActivity, R.color.mobile_color_on_surface_secondary));
        SpannableStringBuilder text = new SpannableStringBuilder(name).append("\u00a0 ");
        text.setSpan(new ImageSpan(mark, android.os.Build.VERSION.SDK_INT >= 29
                ? ImageSpan.ALIGN_CENTER : ImageSpan.ALIGN_BASELINE), text.length() - 1, text.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    private void openAbout() {
        if (mHeader != null) {
            String meta = mHeader.handle != null ? mHeader.handle + " • " + mHeader.stats : mHeader.stats;
            DescriptionSheet.create(mActivity, mHeader.name, meta, null, null, mHeader.description, 0, 1,
                    new DescriptionSheet.Listener() {
                        @Override
                        public void onTimestampClicked(long positionMs) {
                            // No video here: with a duration of 1 ms no time counts as one.
                        }

                        @Override
                        public void onHashtagClicked(String hashtag) {
                            SearchPresenter.instance(mActivity).startSearch(hashtag);
                        }
                    }).show();
        }
    }

    // Subscribe

    private void setChannel(String id, @Nullable String name, @Nullable String avatarUrl) {
        Channel known = SubscribedChannels.find(id);
        mChannel = known != null ? known : SubscribedChannels.channel(id, name != null ? name : "", avatarUrl);
        mSubscribed = known != null;
        mTouched = false;
        mSubscriptionKnown = known != null;
        showSubscribe(); // by the known list, at once; the answer corrects it
        if (known == null || SubscribedChannels.getBell(known) == -1) {
            mBellSheet.refresh(mChannel);
        }
    }

    private void showSubscribe() {
        mSubscribe.setVisibility(View.VISIBLE);
        mSubscribe.setBackgroundResource(mSubscribed ? R.drawable.bg_channel_subscribed : R.drawable.bg_channel_subscribe);
        mSubscribeLabel.setText(mSubscribed ? R.string.mobile_watch_subscribed : R.string.mobile_watch_subscribe);
        mSubscribeLabel.setTextColor(ContextCompat.getColor(mActivity,
                mSubscribed ? R.color.mobile_color_on_surface : R.color.mobile_color_on_inverse_surface));
        mBell.setVisibility(mSubscribed ? View.VISIBLE : View.GONE);
        mChevron.setVisibility(mSubscribed ? View.VISIBLE : View.GONE);
        if (mChannel != null) {
            mBell.setImageResource(ChannelBellSheet.icon(mChannel));
        }
    }

    private void onSubscribeTapped() {
        if (mChannel == null) {
            return;
        }
        if (mSubscribed) {
            mBellSheet.open(mChannel);
        } else {
            setSubscribed(mChannel, true);
        }
    }

    /** Shown at once, and taken back if YouTube does not accept it. */
    private void setSubscribed(Channel channel, boolean subscribed) {
        mTouched = true;
        apply(channel, subscribed);
        com.liskovsoft.mediaserviceinterfaces.MediaItemService service =
                YouTubeServiceManager.instance().getMediaItemService();
        RxHelper.execute(subscribed ? service.subscribeObserve(channel.id) : service.unsubscribeObserve(channel.id),
                error -> {
                    Log.e(TAG, "subscribe: " + error.getMessage());
                    apply(channel, !subscribed);
                    MessageHelpers.showMessage(mActivity, subscribed ? R.string.subscribe_failed : R.string.unsubscribe_failed);
                }, () -> {
                    SuggestionsController.onUserStateChanged(); // kept watch pages carry the old state
                    mBellSheet.forgetStates();
                    if (subscribed) {
                        mBellSheet.refresh(channel); // a new subscription's bell
                    }
                });
    }

    private void apply(Channel channel, boolean subscribed) {
        if (subscribed) {
            SubscribedChannels.add(channel);
        } else {
            SubscribedChannels.remove(channel);
        }
        if (channel.isSame(mChannel)) {
            mSubscribed = subscribed;
            showSubscribe();
        }
    }
}
