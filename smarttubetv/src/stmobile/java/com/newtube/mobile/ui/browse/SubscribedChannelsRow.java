package com.newtube.mobile.ui.browse;

import android.content.Context;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.tv.R;
import com.newtube.mobile.ui.common.ChannelAvatars;
import com.newtube.mobile.ui.common.SubscribedChannels;
import com.newtube.mobile.ui.common.SubscribedChannels.Channel;

import java.util.List;

/**
 * NEWTUBE(channel-row): the first row of the Subscriptions grid, like YouTube's: the subscribed
 * channels side by side, a dot on those with new videos, and "All" below them. A tap narrows the feed to
 * that channel, another tap widens it again; the row itself keeps its place and height. It scrolls away with
 * the cards.
 */
final class SubscribedChannelsRow extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    /** Apart from {@link VideoCardAdapter}'s: both share the grid's pool. */
    static final int VIEW_TYPE = 100;
    private static final Object PAYLOAD_SELECTION = new Object();
    private static final Object PAYLOAD_SEEN = new Object();

    interface OnChannelClick {
        void onClick(Channel channel);
    }

    private final ChannelAdapter mChannels;
    private final Runnable mOnAll;
    private boolean mShown;
    private boolean mHasAll;

    SubscribedChannelsRow(OnChannelClick onChannel, Runnable onAll) {
        mChannels = new ChannelAdapter(onChannel);
        mOnAll = onAll;
    }

    /** The channel the feed is narrowed to, or null. */
    void select(@Nullable Channel channel) {
        if (mChannels.mSelected == channel) {
            return;
        }
        mChannels.mSelected = channel;
        mChannels.notifyItemRangeChanged(0, mChannels.getItemCount(), PAYLOAD_SELECTION);
    }

    /** Returns true when the row has just appeared. */
    boolean show(boolean shown, boolean hasAll) {
        List<Channel> channels = SubscribedChannels.get();
        shown &= !channels.isEmpty();
        if (shown && mChannels.getCurrentList() != channels) {
            mChannels.submitList(channels);
        }
        if (shown && mShown && mHasAll != hasAll) {
            mHasAll = hasAll;
            notifyItemChanged(0);
        }
        mHasAll = hasAll;
        if (shown == mShown) {
            return false;
        }
        mShown = shown;
        if (shown) {
            notifyItemInserted(0);
        } else {
            notifyItemRemoved(0);
        }
        return shown;
    }

    @Override
    public int getItemCount() {
        return mShown ? 1 : 0;
    }

    @Override
    public int getItemViewType(int position) {
        return VIEW_TYPE;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View row = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_subscribed_channels_row, parent, false);
        RecyclerView list = row.findViewById(R.id.subscribed_channels_list);
        list.setLayoutManager(new LinearLayoutManager(parent.getContext(), RecyclerView.HORIZONTAL, false));
        list.setItemAnimator(null);
        list.setAdapter(mChannels);
        row.findViewById(R.id.subscribed_channels_all).setOnClickListener(v -> mOnAll.run());
        return new RecyclerView.ViewHolder(row) { };
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        holder.itemView.findViewById(R.id.subscribed_channels_all).setVisibility(mHasAll ? View.VISIBLE : View.GONE);
    }

    private static final class ChannelAdapter extends ListAdapter<Channel, ChannelHolder> {
        private static final DiffUtil.ItemCallback<Channel> DIFF = new DiffUtil.ItemCallback<Channel>() {
            @Override
            public boolean areItemsTheSame(@NonNull Channel a, @NonNull Channel b) {
                return a.isSame(b);
            }

            @Override
            public boolean areContentsTheSame(@NonNull Channel a, @NonNull Channel b) {
                return a.hasNew == b.hasNew && a.name.equals(b.name)
                        && java.util.Objects.equals(a.avatarUrl, b.avatarUrl);
            }

            /** Only the dot goes when a channel is tapped: loading its avatar again blinked. */
            @Override
            public Object getChangePayload(@NonNull Channel a, @NonNull Channel b) {
                return a.name.equals(b.name) && java.util.Objects.equals(a.avatarUrl, b.avatarUrl)
                        ? PAYLOAD_SEEN : null;
            }
        };

        private final OnChannelClick mOnClick;
        @Nullable private Channel mSelected;

        ChannelAdapter(OnChannelClick onClick) {
            super(DIFF);
            mOnClick = onClick;
        }

        @NonNull
        @Override
        public ChannelHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ChannelHolder holder = new ChannelHolder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_subscribed_channel, parent, false));
            holder.itemView.setOnClickListener(v -> {
                int position = holder.getBindingAdapterPosition();
                if (position != RecyclerView.NO_POSITION) {
                    mOnClick.onClick(getItem(position));
                }
            });
            return holder;
        }

        @Override
        public void onBindViewHolder(@NonNull ChannelHolder holder, int position) {
            holder.bind(getItem(position));
            bindSelection(holder, getItem(position));
        }

        @Override
        public void onBindViewHolder(@NonNull ChannelHolder holder, int position, @NonNull List<Object> payloads) {
            if (payloads.isEmpty()) {
                onBindViewHolder(holder, position);
            } else {
                holder.bindSeen(getItem(position));
                bindSelection(holder, getItem(position));
            }
        }

        private void bindSelection(ChannelHolder holder, Channel channel) {
            boolean selected = channel.isSame(mSelected);
            holder.itemView.setSelected(selected);
            holder.mRing.setVisibility(selected ? View.VISIBLE : View.GONE);
            holder.mName.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private static final class ChannelHolder extends RecyclerView.ViewHolder {
        private final ImageView mAvatar;
        private final View mRing;
        private final View mDot;
        private final TextView mName;

        ChannelHolder(View view) {
            super(view);
            mAvatar = view.findViewById(R.id.subscribed_channel_avatar);
            mRing = view.findViewById(R.id.subscribed_channel_ring);
            mDot = view.findViewById(R.id.subscribed_channel_dot);
            mName = view.findViewById(R.id.subscribed_channel_name);
        }

        void bind(Channel channel) {
            mName.setText(channel.name);
            bindSeen(channel);
            ChannelAvatars.show(mAvatar, channel.avatarUrl);
        }

        void bindSeen(Channel channel) {
            Context context = itemView.getContext();
            mDot.setVisibility(channel.hasNew ? View.VISIBLE : View.GONE);
            itemView.setContentDescription(channel.hasNew
                    ? context.getString(R.string.mobile_channel_new_videos, channel.name) : channel.name);
        }
    }
}
