package com.newtube.mobile.ui.browse;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.SuggestionsController;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;
import com.newtube.mobile.ui.common.SkeletonView;
import com.newtube.mobile.ui.common.ChannelAvatars;
import com.newtube.mobile.ui.common.ChannelHandles;
import com.newtube.mobile.ui.common.SubscribedChannels;
import com.newtube.mobile.ui.common.SubscribedChannels.Channel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * NEWTUBE(channels-page): "All" of the Subscriptions channel row (and Channels of the You tab), as in
 * YouTube: one line per channel - avatar, name, handle, bell - under a chip that picks the order. It
 * covers the Channels section's grid of cards, which stays as the fallback while no list is known.
 *
 * <p>The bell's state comes with none of the lists: {@link ChannelBellSheet} asks for it while
 * the row is on screen. As in YouTube, the page opens with a skeleton until the first screen's bells
 * are there, so none changes under the eye; they are remembered, so later it opens at once.</p>
 */
final class SubscribedChannelsPage {
    private static final int TYPE_SORT = 0;
    private static final int TYPE_CHANNEL = 1;
    private static final Object PAYLOAD_DETAILS = new Object();

    private static final int FIRST_SCREEN = 10;
    /** A slow network must not hold back the names. */
    private static final long MAX_WAIT_MS = 4_000;

    interface OnChannelClick {
        void onClick(Channel channel);
    }

    private final Activity mActivity;
    private final RecyclerView mList;
    private final SkeletonView mSkeleton;
    private final OnChannelClick mOnClick;
    private final Runnable mOnChanged;
    private final PageAdapter mAdapter = new PageAdapter();
    private List<Channel> mSource = Collections.emptyList();
    private List<Channel> mChannels = Collections.emptyList();
    private final ChannelBellSheet mBellSheet;
    private final Runnable mReveal = this::reveal;
    /** The skeleton is up and the list has no rows yet. */
    private boolean mWaiting;

    /** {@code onChanged}: the subscriptions were changed here. */
    SubscribedChannelsPage(Activity activity, RecyclerView list, SkeletonView skeleton, OnChannelClick onClick,
            Runnable onChanged) {
        mActivity = activity;
        mList = list;
        mSkeleton = skeleton;
        mOnClick = onClick;
        mOnChanged = onChanged;
        mBellSheet = new ChannelBellSheet(activity, new ChannelBellSheet.Listener() {
            @Override
            public void onBellChanged(Channel channel) {
                updateDetails(channel);
                revealIfReady();
            }

            @Override
            public void onUnsubscribe(Channel channel) {
                unsubscribe(channel);
            }
        });
        list.setLayoutManager(new LinearLayoutManager(activity));
        list.setItemAnimator(null);
        list.setHasFixedSize(true);
        list.setAdapter(mAdapter);
    }

    /** Shown only while there are channels. Returns whether it is. */
    boolean show(boolean shown) {
        List<Channel> channels = SubscribedChannels.get();
        shown &= !channels.isEmpty();
        boolean appears = shown && mList.getVisibility() != View.VISIBLE;
        if (shown && mSource != channels) {
            mSource = channels;
            mBellSheet.forgetStates();
            sort();
        }
        if (appears) {
            mWaiting = true;
            mSkeleton.show();
            mAdapter.notifyDataSetChanged();
            mList.postDelayed(mReveal, MAX_WAIT_MS);
        } else if (!shown) {
            mWaiting = false;
            mSkeleton.hide();
            mList.removeCallbacks(mReveal);
            mBellSheet.stopPrefetch();
        }
        if (mWaiting) {
            for (Channel channel : firstScreen()) {
                requestDetails(channel);
            }
            revealIfReady();
        }
        mList.setVisibility(shown ? View.VISIBLE : View.GONE);
        return shown;
    }

    private List<Channel> firstScreen() {
        return mChannels.subList(0, Math.min(FIRST_SCREEN, mChannels.size()));
    }

    private void requestDetails(Channel channel) {
        ChannelHandles.request(mActivity.getApplicationContext(), channel.id, this::onHandle);
        mBellSheet.prefetch(channel);
    }

    private void revealIfReady() {
        if (!mWaiting) {
            return;
        }
        for (Channel channel : firstScreen()) {
            if (!mBellSheet.isSettled(channel)) {
                return;
            }
        }
        reveal();
    }

    private void reveal() {
        mList.removeCallbacks(mReveal);
        if (!mWaiting) {
            return;
        }
        mWaiting = false;
        mAdapter.notifyDataSetChanged();
        mList.scrollToPosition(0);
        mSkeleton.setLoading(false, true, mList);
    }

    private void sort() {
        mChannels = SubscribedChannels.sorted(mSource, SubscribedChannels.getSort());
        mAdapter.notifyDataSetChanged();
    }

    private int sortLabel(int sort) {
        switch (sort) {
            case SubscribedChannels.SORT_NEW:
                return R.string.mobile_channels_sort_new;
            case SubscribedChannels.SORT_NAME:
                return R.string.mobile_channels_sort_name;
            default:
                return R.string.mobile_channels_sort_relevant;
        }
    }

    private void chooseSort() {
        AppDialogPresenter dialog = AppDialogPresenter.instance(mActivity);
        List<OptionItem> items = new ArrayList<>();
        int current = SubscribedChannels.getSort();
        for (int sort : new int[] {SubscribedChannels.SORT_RELEVANT, SubscribedChannels.SORT_NEW, SubscribedChannels.SORT_NAME}) {
            items.add(UiOptionItem.from(mActivity.getString(sortLabel(sort)), item -> {
                SubscribedChannels.setSort(sort);
                sort();
                mList.scrollToPosition(0);
                dialog.closeDialog();
            }, sort == current));
        }
        String title = mActivity.getString(R.string.mobile_channels_sort_title);
        dialog.appendRadioCategory(title, items);
        dialog.showDialog(title);
    }

    private void unsubscribe(Channel channel) {
        RxHelper.execute(YouTubeServiceManager.instance().getMediaItemService().unsubscribeObserve(channel.id),
                error -> MessageHelpers.showMessage(mActivity, error.getLocalizedMessage()));
        SuggestionsController.onUserStateChanged(); // kept watch pages carry the old subscribe state
        SubscribedChannels.remove(channel);
        MessageHelpers.showMessage(mActivity, mActivity.getString(R.string.mobile_unsubscribed_from, channel.name));
        mOnChanged.run();
    }

    // Rows

    private void updateDetails(@Nullable Channel channel) {
        for (int i = 0; channel != null && !mWaiting && i < mChannels.size(); i++) {
            if (mChannels.get(i).isSame(channel)) {
                mAdapter.notifyItemChanged(i + 1, PAYLOAD_DETAILS);
                return;
            }
        }
    }

    private void onHandle(String channelId) {
        updateDetails(SubscribedChannels.find(channelId));
    }

    private final class PageAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @Override
        public int getItemCount() {
            return mWaiting || mChannels.isEmpty() ? 0 : mChannels.size() + 1;
        }

        @Override
        public int getItemViewType(int position) {
            return position == 0 ? TYPE_SORT : TYPE_CHANNEL;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LayoutInflater inflater = LayoutInflater.from(parent.getContext());
            if (viewType == TYPE_SORT) {
                View row = inflater.inflate(R.layout.item_channels_page_sort, parent, false);
                row.findViewById(R.id.channels_page_sort).setOnClickListener(v -> chooseSort());
                return new RecyclerView.ViewHolder(row) { };
            }
            ChannelHolder holder = new ChannelHolder(inflater.inflate(R.layout.item_channels_page_channel, parent, false));
            holder.itemView.setOnClickListener(v -> {
                if (holder.mChannel != null) {
                    mOnClick.onClick(holder.mChannel);
                }
            });
            holder.mBell.setOnClickListener(v -> {
                Channel channel = holder.mChannel;
                if (channel == null) {
                    return;
                }
                if (ChannelBellSheet.hasBell(channel)) {
                    mBellSheet.open(channel);
                } else {
                    mOnClick.onClick(channel); // its page has the button
                }
            });
            return holder;
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (holder instanceof ChannelHolder) {
                ((ChannelHolder) holder).bind(mChannels.get(position - 1));
            } else {
                ((TextView) holder.itemView.findViewById(R.id.channels_page_sort_label))
                        .setText(sortLabel(SubscribedChannels.getSort()));
            }
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position, @NonNull List<Object> payloads) {
            if (!payloads.isEmpty() && holder instanceof ChannelHolder) {
                ((ChannelHolder) holder).bindDetails(mChannels.get(position - 1));
            } else {
                onBindViewHolder(holder, position);
            }
        }
    }

    private final class ChannelHolder extends RecyclerView.ViewHolder {
        private final ImageView mAvatar;
        private final View mDot;
        private final TextView mName;
        private final TextView mHandle;
        private final View mBell;
        private final ImageView mBellIcon;
        @Nullable private Channel mChannel;

        ChannelHolder(View view) {
            super(view);
            mAvatar = view.findViewById(R.id.channels_page_avatar);
            mDot = view.findViewById(R.id.channels_page_dot);
            mName = view.findViewById(R.id.channels_page_name);
            mHandle = view.findViewById(R.id.channels_page_handle);
            mBell = view.findViewById(R.id.channels_page_bell);
            mBellIcon = view.findViewById(R.id.channels_page_bell_icon);
        }

        void bind(Channel channel) {
            mName.setText(channel.name);
            mName.setContentDescription(channel.hasNew
                    ? mActivity.getString(R.string.mobile_channel_new_videos, channel.name) : null);
            mDot.setVisibility(channel.hasNew ? View.VISIBLE : View.GONE);
            mBell.setContentDescription(mActivity.getString(R.string.mobile_channel_bell, channel.name));
            ChannelAvatars.show(mAvatar, channel.avatarUrl);
            bindDetails(channel);
            requestDetails(channel);
        }

        void bindDetails(Channel channel) {
            mChannel = channel;
            String handle = ChannelHandles.get(mActivity, channel.id);
            mHandle.setText(handle);
            mHandle.setVisibility(handle != null ? View.VISIBLE : View.GONE);
            mBellIcon.setImageResource(ChannelBellSheet.icon(channel));
        }
    }
}
