package com.newtube.mobile.ui.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import com.liskovsoft.smartyoutubetv2.tv.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

@RunWith(RobolectricTestRunner.class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = 34, application = android.app.Application.class, qualifiers = "w393dp-h873dp-night-xxhdpi")
public class SkeletonViewTest {
    @Test
    public void bothSkeletonsInflateAndGoOnceTheContentIsIn() {
        Activity activity = Robolectric.buildActivity(Activity.class).get();
        activity.setTheme(R.style.Theme_NewTube);
        for (int layout : new int[] {R.layout.mobile_watch_actions_skeleton, R.layout.mobile_watch_related_skeleton}) {
            SkeletonView skeleton = (SkeletonView) activity.getLayoutInflater()
                    .inflate(layout, new FrameLayout(activity), false);
            assertEquals(View.GONE, skeleton.getVisibility());
            skeleton.show();
            assertTrue(skeleton.isLoading());
            assertEquals(View.VISIBLE, skeleton.getVisibility());
            skeleton.measure(View.MeasureSpec.makeMeasureSpec(1179, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(144, View.MeasureSpec.AT_MOST));
            assertTrue(skeleton.getMeasuredHeight() > 0);
            skeleton.reveal(); // off screen: at once
            assertFalse(skeleton.isLoading());
            assertEquals(View.GONE, skeleton.getVisibility());
        }
    }

    @Test
    public void aListsRowsAreMadeWhenItShowsAndKeepTheirHeight() {
        Activity activity = Robolectric.buildActivity(Activity.class).get();
        activity.setTheme(R.style.Theme_NewTube);
        for (int layout : new int[] {R.layout.mobile_feed_skeleton, R.layout.item_mobile_comment_skeleton}) {
            SkeletonView skeleton = (SkeletonView) activity.getLayoutInflater()
                    .inflate(layout, new FrameLayout(activity), false);
            assertEquals(0, skeleton.getChildCount());
            skeleton.show();
            LinearLayout rows = (LinearLayout) skeleton.getChildAt(0);
            skeleton.measure(View.MeasureSpec.makeMeasureSpec(1179, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY));
            assertTrue(rows.getMeasuredHeight() > 1000);
            assertEquals(rows.getChildAt(0).getMeasuredHeight(),
                    rows.getChildAt(rows.getChildCount() - 1).getMeasuredHeight());
            skeleton.setLoading(false, false, null); // nothing came
            assertEquals(View.GONE, skeleton.getVisibility());
        }
    }

    @Test
    public void theRowsCanChangeWhileLoading() {
        Activity activity = Robolectric.buildActivity(Activity.class).get();
        activity.setTheme(R.style.Theme_NewTube);
        FeedSkeletonView skeleton = (FeedSkeletonView) activity.getLayoutInflater()
                .inflate(R.layout.mobile_feed_skeleton, new FrameLayout(activity), false);
        skeleton.show();
        LinearLayout rows = (LinearLayout) skeleton.getChildAt(0);
        View before = rows.getChildAt(0);
        skeleton.setRow(R.layout.item_mobile_skeleton_post);
        assertNotSame(before, rows.getChildAt(0));
        skeleton.setSpaceAbove(90);
        assertEquals(90, skeleton.getPaddingTop());
        skeleton.setSpaceAbove(0);
        assertEquals(0, skeleton.getPaddingTop());
    }
}
