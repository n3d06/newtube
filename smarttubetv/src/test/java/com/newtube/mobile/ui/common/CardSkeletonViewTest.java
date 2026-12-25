package com.newtube.mobile.ui.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.tv.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

import java.util.List;

/** The skeleton's blocks sit exactly where the card's own views will be. */
@RunWith(RobolectricTestRunner.class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = 34, application = android.app.Application.class, qualifiers = "w393dp-h873dp-xxhdpi")
public class CardSkeletonViewTest {
    private final Context context = new ContextThemeWrapper(
            RuntimeEnvironment.getApplication(), R.style.Theme_NewTube);

    @Test
    public void feedBlocksMatchTheCard() {
        for (boolean avatars : new boolean[] {true, false}) {
            CardSkeletonView skeleton = skeleton(R.layout.mobile_feed_skeleton, avatars);
            // The grid's padding, then the card's own margins.
            int spacing = context.getResources().getDimensionPixelSize(R.dimen.mobile_card_spacing);
            View card = card(R.layout.item_video_card);
            card.findViewById(R.id.video_channel_avatar).setVisibility(avatars ? View.VISIBLE : View.GONE);
            layout(card, skeleton.getWidth() - 4 * spacing);

            assertEquals(spacing, skeleton.getPaddingLeft());
            assertEquals(card.getHeight() + 2 * spacing, skeleton.cellHeight());
            List<CardSkeletonView.Block> blocks = skeleton.blocks();
            assertEquals(avatars ? 5 : 4, blocks.size());
            assertEquals(bounds(card, R.id.video_thumbnail_frame, spacing), blocks.get(0).bounds);
            assertEquals(context.getResources().getDimension(R.dimen.mobile_card_corner_radius),
                    blocks.get(0).radius, 0f);
            if (avatars) {
                assertEquals(bounds(card, R.id.video_channel_avatar, spacing), blocks.get(1).bounds);
            }
            int text = avatars ? 2 : 1;
            assertOnText(bounds(card, R.id.video_title, spacing), blocks.get(text), blocks.get(text + 1));
            assertOnText(bounds(card, R.id.video_meta, spacing), blocks.get(text + 2));
        }
    }

    @Test
    public void relatedBlocksMatchTheRow() {
        CardSkeletonView skeleton = skeleton(R.layout.mobile_watch_related_skeleton, false);
        View row = card(R.layout.item_mobile_related_video);
        layout(row, skeleton.getWidth());

        assertEquals(row.getHeight(), skeleton.cellHeight());
        assertEquals(3 * row.getHeight(), skeleton.getHeight());
        List<CardSkeletonView.Block> blocks = skeleton.blocks();
        assertEquals(4, blocks.size());
        assertEquals(bounds(row, R.id.related_thumbnail, 0), blocks.get(0).bounds);
        assertOnText(bounds(row, R.id.related_title, 0), blocks.get(1), blocks.get(2));
        assertOnText(bounds(row, R.id.related_subtitle, 0), blocks.get(3));
    }

    @Test
    @Config(qualifiers = "w873dp-h393dp-land-xxhdpi")
    public void landscapeHasTheFeedsColumns() {
        CardSkeletonView skeleton = skeleton(R.layout.mobile_feed_skeleton, true);

        assertEquals(2, skeleton.columns());
        assertEquals(MobileGrid.computeSpanCount(context), skeleton.columns());
        assertTrue(skeleton.blocks().get(0).bounds.right < skeleton.getWidth() / 2f);
    }

    @Test
    public void nothingIsInflatedUntilItIsMeasured() {
        CardSkeletonView skeleton = (CardSkeletonView) LayoutInflater.from(context)
                .inflate(R.layout.mobile_feed_skeleton, new FrameLayout(context), false);
        skeleton.setAvatarsShown(true);
        assertFalse(skeleton.isInflated());

        layout(skeleton, 1080);
        assertTrue(skeleton.isInflated());
        assertEquals(0, skeleton.getChildCount());
    }

    @Test
    public void theChannelRowPushesTheCardsDownByItsOwnHeight() {
        CardSkeletonView plain = skeleton(R.layout.mobile_feed_skeleton, true);
        CardSkeletonView skeleton = skeleton(R.layout.mobile_feed_skeleton, true);
        skeleton.setChannelsShown(true);
        layout(skeleton, plain.getWidth());
        View channel = LayoutInflater.from(context)
                .inflate(R.layout.item_subscribed_channel, new FrameLayout(context), false);
        ((TextView) channel.findViewById(R.id.subscribed_channel_name)).setText("Channel");
        layout(channel, channel.getLayoutParams().width);

        assertEquals(plain.getHeight() + channel.getHeight(), skeleton.getHeight());
        assertEquals(bounds(channel, R.id.subscribed_channel_avatar, 0), skeleton.channelBlocks().get(0).bounds);
        assertTrue(plain.channelBlocks().isEmpty());

        skeleton.setSpaceAbove(500); // the real row is up: only its room
        layout(skeleton, plain.getWidth());
        assertEquals(plain.getHeight() + 500, skeleton.getHeight());
        assertTrue(skeleton.channelBlocks().isEmpty());
    }

    /** The bars start at the text's left edge and stand on its lines, one under the other. */
    private static void assertOnText(RectF text, CardSkeletonView.Block... bars) {
        float above = text.top;
        for (CardSkeletonView.Block bar : bars) {
            assertEquals(text.left, bar.bounds.left, 0f);
            assertTrue(bar.bounds.right <= text.right);
            assertTrue(bar.bounds.bottom > above); // the baseline: test fonts have no real ascent
            assertTrue(bar.bounds.bottom <= text.bottom);
            above = bar.bounds.bottom;
        }
    }

    private CardSkeletonView skeleton(int layout, boolean avatars) {
        CardSkeletonView skeleton = (CardSkeletonView) LayoutInflater.from(context)
                .inflate(layout, new FrameLayout(context), false);
        skeleton.setAvatarsShown(avatars);
        layout(skeleton, context.getResources().getDisplayMetrics().widthPixels);
        return skeleton;
    }

    private View card(int layout) {
        View card = LayoutInflater.from(context).inflate(layout, new FrameLayout(context), false);
        for (int id : new int[] {R.id.video_title, R.id.related_title}) {
            TextView title = card.findViewById(id);
            if (title != null) {
                title.setText("A title\non two lines");
            }
        }
        for (int id : new int[] {R.id.video_meta, R.id.related_subtitle}) {
            TextView meta = card.findViewById(id);
            if (meta != null) {
                meta.setText("Channel");
            }
        }
        return card;
    }

    private static void layout(View view, int width) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
    }

    private static RectF bounds(View root, int id, int offset) {
        View view = root.findViewById(id);
        Rect bounds = new Rect(0, 0, view.getWidth(), view.getHeight());
        ((ViewGroup) root).offsetDescendantRectToMyCoords(view, bounds);
        bounds.offset(offset, offset);
        return new RectF(bounds);
    }
}
