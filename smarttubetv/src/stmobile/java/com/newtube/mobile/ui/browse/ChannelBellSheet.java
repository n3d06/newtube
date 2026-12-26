package com.newtube.mobile.ui.browse;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.liskovsoft.mediaserviceinterfaces.data.NotificationState;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;
import com.newtube.mobile.ui.common.SubscribedChannels;
import com.newtube.mobile.ui.common.SubscribedChannels.Channel;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * NEWTUBE(channels-page): the bell of a subscribed channel. YouTube gives its state only with the
 * watch data of the channel's videos (~0.8 s), so the sheet opens at once with the state last known
 * and corrects its check mark when the answer lands. An option tapped before that is taken at once
 * too, and sent as soon as the answer brings what the request needs.
 *
 * <p>So that the check mark is there from the start, channels whose state was never seen are asked for
 * while their rows are on screen ({@link #prefetch}); the state is then remembered on disk.</p>
 */
public final class ChannelBellSheet {
    private static final String TAG = ChannelBellSheet.class.getSimpleName();

    /** Places in YouTube's list of options (NotificationsServiceIntWrapper). */
    static final int ALL = 0;
    static final int PERSONALIZED = 1;
    static final int NONE = 2;
    private static final int[] LABELS = {R.string.mobile_channel_bell_all,
            R.string.mobile_channel_bell_personalized, R.string.mobile_channel_bell_none};

    private static final int PREFETCH_AT_ONCE = 5;
    /** About a screen of rows: those scrolled past give way, and are asked for when they come back. */
    private static final int PREFETCH_QUEUE = 12;

    public interface Listener {
        /** Its state is known or changed ({@link SubscribedChannels#getBell}), or could not be had. */
        void onBellChanged(Channel channel);

        void onUnsubscribe(Channel channel);

        /** The answer that brings a channel's bell tells this too, just before it. */
        default void onSubscription(Channel channel, boolean subscribed) {
        }
    }

    private final Activity mActivity;
    private final Listener mListener;
    private final Map<String, List<NotificationState>> mStates = new HashMap<>();
    private final Set<String> mLoading = new HashSet<>();
    /** Channel id -> the option before the one tapped while its states were still loading. */
    private final Map<String, Integer> mWaitingFrom = new HashMap<>();

    private final ArrayDeque<Channel> mPrefetch = new ArrayDeque<>();
    /** Asked for ahead once: a channel that gives no answer is not asked again on every bind. */
    private final Set<String> mPrefetched = new HashSet<>();

    @Nullable private BottomSheetDialog mSheet;
    @Nullable private Channel mShown;

    public ChannelBellSheet(Activity activity, Listener listener) {
        mActivity = activity;
        mListener = listener;
    }

    /** The answers are an account's, and can be changed elsewhere: not kept beyond a list's life. */
    public void forgetStates() {
        mStates.clear();
        mPrefetched.clear();
    }

    /** A row of {@code channel} is on screen. */
    void prefetch(Channel channel) {
        if (!hasBell(channel) || SubscribedChannels.getBell(channel) != -1 || mPrefetched.contains(channel.id)) {
            return;
        }
        for (Channel queued : mPrefetch) {
            if (queued.isSame(channel)) {
                return;
            }
        }
        mPrefetch.add(channel);
        if (mPrefetch.size() > PREFETCH_QUEUE) {
            mPrefetch.remove();
        }
        prefetchNext();
    }

    /** Nothing more to wait for: known, or asked for without an answer. */
    boolean isSettled(Channel channel) {
        return !hasBell(channel) || SubscribedChannels.getBell(channel) != -1
                || mPrefetched.contains(channel.id) && !mLoading.contains(channel.id);
    }

    void stopPrefetch() {
        mPrefetch.clear();
    }

    private void prefetchNext() {
        while (mLoading.size() < PREFETCH_AT_ONCE && !mPrefetch.isEmpty()) {
            Channel channel = mPrefetch.remove();
            if (mPrefetched.add(channel.id) && !mStates.containsKey(channel.id)) {
                load(channel);
            }
        }
    }

    /** Asks for the channel's state now, whatever is remembered. */
    public void refresh(Channel channel) {
        if (hasBell(channel)) {
            load(channel);
        }
    }

    public void dismiss() {
        if (mSheet != null) {
            mSheet.dismiss();
        }
    }

    /** By the remembered state; a plain bell while unknown. */
    public static int icon(Channel channel) {
        int bell = SubscribedChannels.getBell(channel);
        return bell == ALL ? R.drawable.ic_channel_bell_all
                : bell == NONE ? R.drawable.ic_channel_bell_off : R.drawable.ic_channel_bell;
    }

    static boolean hasBell(Channel channel) {
        return channel.id != null && channel.id.startsWith("UC");
    }

    /** {@code channel} must {@link #hasBell have one}. */
    public void open(Channel channel) {
        BottomSheetDialog sheet = new BottomSheetDialog(mActivity);
        View content = LayoutInflater.from(mActivity).inflate(R.layout.sheet_mobile_channel_bell, null);
        ((TextView) content.findViewById(R.id.channel_bell_title)).setText(channel.name);
        ViewGroup options = content.findViewById(R.id.channel_bell_options);
        for (int i = 0; i < LABELS.length; i++) {
            int option = i;
            addRow(options, LABELS[i], () -> {
                sheet.dismiss();
                choose(channel, option);
            });
        }
        addRow(content.findViewById(R.id.channel_bell_actions), R.string.unsubscribe_from_channel, () -> {
            sheet.dismiss();
            mListener.onUnsubscribe(channel);
        });
        sheet.setContentView(content);
        sheet.getBehavior().setSkipCollapsed(true);
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        sheet.setOnDismissListener(d -> {
            if (mSheet == sheet) {
                mSheet = null;
                mShown = null;
            }
        });
        mSheet = sheet;
        mShown = channel;
        showChecked(channel);
        sheet.show();
        if (!mStates.containsKey(channel.id)) {
            load(channel);
        }
    }

    private void addRow(ViewGroup parent, int labelRes, Runnable onClick) {
        View row = LayoutInflater.from(mActivity).inflate(R.layout.item_mobile_quality_row, parent, false);
        ((TextView) row.findViewById(R.id.quality_row_label)).setText(labelRes);
        row.setOnClickListener(v -> onClick.run());
        parent.addView(row);
    }

    private void showChecked(Channel channel) {
        if (mSheet == null || !channel.isSame(mShown)) {
            return;
        }
        ViewGroup options = mSheet.findViewById(R.id.channel_bell_options);
        int checked = SubscribedChannels.getBell(channel);
        for (int i = 0; options != null && i < options.getChildCount(); i++) {
            options.getChildAt(i).setSelected(i == checked);
            options.getChildAt(i).findViewById(R.id.quality_row_check)
                    .setVisibility(i == checked ? View.VISIBLE : View.INVISIBLE);
        }
    }

    private void showFailed(Channel channel) {
        if (mSheet == null || !channel.isSame(mShown)) {
            return;
        }
        mSheet.findViewById(R.id.channel_bell_options).setVisibility(View.GONE);
        mSheet.findViewById(R.id.channel_bell_failed).setVisibility(View.VISIBLE);
    }

    private void load(Channel channel) {
        if (!mLoading.add(channel.id)) {
            return;
        }
        // UC... -> UU...: the channel's uploads as a playlist. Its watch data names the owner's bell.
        // Not cancelled with the sheet: an option may be waiting for it.
        RxHelper.execute(YouTubeServiceManager.instance().getMediaItemService()
                .getMetadataObserve(null, "UU" + channel.id.substring(2), 0, null)
                .doOnNext(metadata -> {
                    boolean own = channel.id.equals(metadata.getChannelId());
                    if (own) {
                        mListener.onSubscription(channel, metadata.isSubscribed());
                    }
                    onStates(channel, own ? metadata.getNotificationStates() : null);
                }), error -> {
            Log.e(TAG, "bell: " + error.getMessage());
            onStates(channel, null); // offline, or a channel without videos
        });
    }

    private void onStates(Channel channel, @Nullable List<NotificationState> states) {
        mLoading.remove(channel.id);
        prefetchNext();
        Integer before = mWaitingFrom.remove(channel.id);
        if (states == null || states.size() != LABELS.length) {
            if (before != null) {
                onNotSent(channel, before);
            }
            showFailed(channel);
            mListener.onBellChanged(channel);
            return;
        }
        mStates.put(channel.id, states);
        if (before != null) {
            send(channel, states.get(SubscribedChannels.getBell(channel)), before);
            return;
        }
        for (int i = 0; i < states.size(); i++) {
            if (states.get(i).isSelected()) {
                remember(channel, i);
                return;
            }
        }
        mListener.onBellChanged(channel);
    }

    private void choose(Channel channel, int option) {
        int before = SubscribedChannels.getBell(channel);
        remember(channel, option);
        List<NotificationState> states = mStates.get(channel.id);
        if (states != null) {
            send(channel, states.get(option), before);
            return;
        }
        if (!mWaitingFrom.containsKey(channel.id)) {
            mWaitingFrom.put(channel.id, before);
        }
        load(channel); // under way, unless it has just failed
    }

    private void send(Channel channel, NotificationState state, int before) {
        RxHelper.execute(YouTubeServiceManager.instance().getNotificationsService().setNotificationStateObserve(state),
                error -> {
                    Log.e(TAG, "bell: " + error.getMessage());
                    mStates.remove(channel.id);
                    onNotSent(channel, before);
                });
    }

    private void onNotSent(Channel channel, int before) {
        remember(channel, before);
        MessageHelpers.showMessage(mActivity, R.string.mobile_channel_bell_failed);
    }

    private void remember(Channel channel, int option) {
        SubscribedChannels.setBell(channel, option);
        showChecked(channel);
        mListener.onBellChanged(channel);
    }
}
