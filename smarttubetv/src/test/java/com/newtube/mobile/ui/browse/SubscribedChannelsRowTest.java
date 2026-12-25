package com.newtube.mobile.ui.browse;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.widget.FrameLayout;

import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.newtube.mobile.ui.common.SubscribedChannels;
import com.newtube.mobile.ui.common.SubscribedChannels.Channel;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The channel row above the Subscriptions cards, in the grid's own adapter setup. */
@RunWith(RobolectricTestRunner.class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, application = android.app.Application.class, qualifiers = "w393dp-h873dp-night-xxhdpi")
public class SubscribedChannelsRowTest {
    private final List<Channel> opened = new ArrayList<>();
    private final List<Channel> viewed = new ArrayList<>();
    private int allOpened;
    private Activity activity;
    private RecyclerView grid;
    private VideoCardAdapter cards;
    private SubscribedChannelsRow row;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).get();
        activity.setTheme(R.style.Theme_NewTube);
        SubscribedChannels.restore("["
                + "{\"id\":\"UCa\",\"name\":\"Mythos Pixel\",\"new\":true},"
                + "{\"id\":\"UCb\",\"name\":\"Dan\",\"new\":true},"
                + "{\"id\":\"UCc\",\"name\":\"Trực Tiếp Game\",\"new\":false},"
                + "{\"id\":\"UCd\",\"name\":\"Phê Phim\",\"new\":false},"
                + "{\"id\":\"UCe\",\"name\":\"ATK\",\"new\":false},"
                + "{\"id\":\"UCf\",\"name\":\"Ani-One\",\"new\":false}]");
        row = new SubscribedChannelsRow(opened::add, viewed::add, () -> allOpened++);
        cards = new VideoCardAdapter(video -> { });
        grid = new RecyclerView(activity);
        int pad = activity.getResources().getDimensionPixelSize(R.dimen.mobile_card_spacing);
        grid.setPadding(pad, 0, pad, 0);
        grid.setClipToPadding(false);
        grid.setItemAnimator(null);
        grid.setLayoutManager(new LinearLayoutManager(activity));
        grid.setAdapter(new ConcatAdapter(
                new ConcatAdapter.Config.Builder().setIsolateViewTypes(false).build(), row, cards));
        FrameLayout root = new FrameLayout(activity);
        root.addView(grid);
        activity.setContentView(root);
        Video video = new Video();
        video.videoId = "dQw4w9WgXcQ";
        video.title = "A video";
        cards.submitList(Arrays.asList(video));
    }

    @After
    public void tearDown() {
        SubscribedChannels.clear();
    }

    @Test
    public void theRowStandsAboveTheCardsAndOpensWhatIsTapped() throws InterruptedException {
        assertTrue(row.show(true, true));
        assertFalse(row.show(true, true)); // already there
        layout();

        assertEquals(2, grid.getChildCount());
        View channels = grid.getChildAt(0);
        assertEquals(0, channels.getLeft()); // edge to edge, over the grid's padding
        assertEquals(grid.getWidth(), channels.getRight());
        assertEquals(channels.getBottom(), grid.getChildAt(1).getTop()
                - activity.getResources().getDimensionPixelSize(R.dimen.mobile_card_spacing), 1);

        RecyclerView list = channels.findViewById(R.id.subscribed_channels_list);
        assertEquals(View.VISIBLE, dot(list, 0));
        assertEquals(View.GONE, dot(list, 2));
        list.getChildAt(1).performClick();
        assertEquals("UCb", opened.get(0).toVideo().channelId);
        SubscribedChannels.markSeen(opened.get(0));
        row.show(true, true);
        for (int i = 0; i < 100 && dot(list, 1) != View.GONE; i++) {
            Thread.sleep(20); // the list is compared on a thread of its own
            layout();
        }
        assertEquals(View.GONE, dot(list, 1));

        channels.findViewById(R.id.subscribed_channels_all).performClick();
        assertEquals(1, allOpened);
    }

    @Test
    public void itLeavesWithItsSectionAndStaysAwayWithoutChannels() {
        row.show(true, true);
        row.show(false, true);
        layout();
        assertEquals(1, grid.getChildCount());

        SubscribedChannels.clear();
        assertFalse(row.show(true, true));
        assertEquals(0, row.getItemCount());
    }

    @Test
    public void theFilteredChannelStandsOutAndOffersItsPage() {
        row.show(true, true);
        layout();
        RecyclerView list = grid.findViewById(R.id.subscribed_channels_list);
        View viewChannel = grid.findViewById(R.id.subscribed_channels_view);
        assertEquals(View.GONE, viewChannel.getVisibility());
        int height = grid.getChildAt(0).getHeight();

        list.getChildAt(1).performClick();
        row.select(opened.get(0));
        SubscribedChannels.markSeen(opened.get(0)); // a newer copy of it is still the same channel
        cards.submitList(null); // the row outlives the feed's cards while the channel loads
        row.show(true, true);
        layout();
        assertEquals(1, grid.getChildCount());
        assertEquals(View.VISIBLE, ring(list, 1));
        assertEquals(View.GONE, ring(list, 0));
        assertEquals(height + activity.getResources().getDimensionPixelSize(R.dimen.mobile_channel_view_height),
                grid.getChildAt(0).getHeight()); // what the skeleton leaves free
        assertEquals(height, list.getHeight());
        viewChannel.performClick();
        assertEquals("UCb", viewed.get(0).toVideo().channelId);

        row.select(null);
        layout();
        assertEquals(View.GONE, viewChannel.getVisibility());
        assertEquals(View.GONE, ring(list, 1));
    }

    private static int ring(RecyclerView list, int index) {
        return list.getChildAt(index).findViewById(R.id.subscribed_channel_ring).getVisibility();
    }

    private static int dot(RecyclerView list, int index) {
        return list.getChildAt(index).findViewById(R.id.subscribed_channel_dot).getVisibility();
    }

    private void layout() {
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 2; i++) { // the second pass takes in the inner list's diff
            grid.measure(View.MeasureSpec.makeMeasureSpec(1179, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1500, View.MeasureSpec.EXACTLY));
            grid.layout(0, 0, 1179, 1500);
            ShadowLooper.idleMainLooper();
        }
    }
}
