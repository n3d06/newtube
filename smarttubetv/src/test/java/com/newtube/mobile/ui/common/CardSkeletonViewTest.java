package com.newtube.mobile.ui.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Rect;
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
            ViewGroup skeleton = skeleton(R.layout.mobile_feed_skeleton, avatars);
            // The grid's padding, then the card's own margins.
            int spacing = context.getResources().getDimensionPixelSize(R.dimen.mobile_card_spacing);
            View card = card(R.layout.item_video_card, skeleton.getWidth() - 4 * spacing);
            card.findViewById(R.id.video_channel_avatar).setVisibility(avatars ? View.VISIBLE : View.GONE);
            layout(card, skeleton.getWidth() - 4 * spacing);

            View ghost = ((ViewGroup) skeleton.getChildAt(0)).getChildAt(0);
            assertEquals(2 * spacing, ghost.getLeft() + skeleton.getPaddingLeft());
            assertEquals(card.getHeight(), ghost.getHeight());
            assertSameBounds(card, ghost, R.id.video_thumbnail_frame, R.id.video_title, R.id.video_meta);
            if (avatars) {
                assertSameBounds(card, ghost, R.id.video_channel_avatar);
            }
        }
    }

    @Test
    public void relatedBlocksMatchTheRow() {
        ViewGroup skeleton = skeleton(R.layout.mobile_watch_related_skeleton, false);
        View row = card(R.layout.item_mobile_related_video, skeleton.getWidth());
        layout(row, skeleton.getWidth());

        View ghost = ((ViewGroup) skeleton.getChildAt(0)).getChildAt(0);
        assertEquals(row.getHeight(), ghost.getHeight());
        assertSameBounds(row, ghost, R.id.related_thumbnail, R.id.related_title, R.id.related_subtitle);
    }

    @Test
    @Config(qualifiers = "w873dp-h393dp-land-xxhdpi")
    public void landscapeHasTheFeedsColumns() {
        ViewGroup skeleton = skeleton(R.layout.mobile_feed_skeleton, true);
        ViewGroup row = (ViewGroup) skeleton.getChildAt(0);

        assertEquals(MobileGrid.computeSpanCount(context), row.getChildCount());
        assertEquals(2, row.getChildCount());
        assertEquals(row.getChildAt(0).getWidth(), row.getChildAt(1).getWidth(), 1); // an odd pixel
    }

    @Test
    public void nothingIsInflatedUntilItShows() {
        CardSkeletonView skeleton = (CardSkeletonView) LayoutInflater.from(context)
                .inflate(R.layout.mobile_feed_skeleton, new FrameLayout(context), false);
        skeleton.setVisibility(View.GONE);
        assertEquals(0, skeleton.getChildCount());

        skeleton.setVisibility(View.VISIBLE);
        assertTrue(skeleton.getChildCount() > 0);
        assertFalse(((ViewGroup) skeleton.getChildAt(0)).getChildAt(0).isClickable());
    }

    private ViewGroup skeleton(int layout, boolean avatars) {
        CardSkeletonView skeleton = (CardSkeletonView) LayoutInflater.from(context)
                .inflate(layout, new FrameLayout(context), false);
        skeleton.setAvatarsShown(avatars);
        skeleton.setVisibility(View.VISIBLE);
        layout(skeleton, context.getResources().getDisplayMetrics().widthPixels);
        return skeleton;
    }

    private View card(int layout, int width) {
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

    private static void assertSameBounds(View card, View ghost, int... ids) {
        for (int id : ids) {
            assertEquals(card.getResources().getResourceEntryName(id), bounds(card, id), bounds(ghost, id));
        }
    }

    private static Rect bounds(View root, int id) {
        View view = root.findViewById(id);
        Rect bounds = new Rect(0, 0, view.getWidth(), view.getHeight());
        ((ViewGroup) root).offsetDescendantRectToMyCoords(view, bounds);
        return bounds;
    }
}
