package com.newtube.mobile.ui.dialog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import androidx.core.view.ViewCompat;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

/** NEWTUBE(sheet-drag): the menu sheet follows the finger, then leaves or settles back. */
@RunWith(RobolectricTestRunner.class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = 34, application = android.app.Application.class)
public class SheetDragLayoutTest {
    private static final int TOP = 1000;
    private static final int HEIGHT = 1000;

    private SheetDragLayout mRoot;
    private FrameLayout mSheet;
    private View mScrim;
    private View mList;
    private int mDismissed;

    @Before
    public void setUp() {
        Context context = RuntimeEnvironment.getApplication();
        mRoot = new SheetDragLayout(context);
        mScrim = new View(context);
        mSheet = new FrameLayout(context);
        mList = new View(context);
        mSheet.addView(mList);
        mSheet.setOnTouchListener((v, event) -> true);
        mRoot.addView(mScrim);
        mRoot.addView(mSheet);
        mRoot.layout(0, 0, 1000, TOP + HEIGHT);
        mScrim.layout(0, 0, 1000, TOP + HEIGHT);
        mSheet.layout(0, TOP, 1000, TOP + HEIGHT);
        mList.layout(0, 100, 1000, HEIGHT);
        mRoot.setUp(mSheet, mScrim, mList, ms -> mDismissed++);
        mRoot.setDraggable(true);
    }

    @Test
    public void theSheetFollowsAFingerOnItsHeader() {
        touch(0, MotionEvent.ACTION_DOWN, TOP + 50);
        touch(500, MotionEvent.ACTION_MOVE, TOP + 150);
        touch(1000, MotionEvent.ACTION_MOVE, TOP + 187);
        assertEquals(37f, mSheet.getTranslationY(), 0.01f);
        touch(1500, MotionEvent.ACTION_MOVE, TOP + 350);
        assertEquals(200f, mSheet.getTranslationY(), 0.01f);
        assertEquals(0.8f, mScrim.getAlpha(), 0.01f);
    }

    @Test
    public void pastAQuarterItLeaves() {
        touch(0, MotionEvent.ACTION_DOWN, TOP + 50);
        touch(500, MotionEvent.ACTION_MOVE, TOP + 150);
        touch(3000, MotionEvent.ACTION_MOVE, TOP + 500);
        touch(5000, MotionEvent.ACTION_UP, TOP + 500);
        assertEquals(1, mDismissed);
    }

    @Test
    public void aListPulledFromItsTopMovesTheSheetAndBack() {
        pull(-120);
        assertEquals(120f, mSheet.getTranslationY(), 0.01f);
        int[] consumed = new int[2];
        mRoot.onNestedPreScroll(mList, 0, 150, consumed, ViewCompat.TYPE_TOUCH);
        assertEquals(0f, mSheet.getTranslationY(), 0.01f);
        assertEquals(120, consumed[1]); // the other 30px scroll the list
        mRoot.onStopNestedScroll(mList, ViewCompat.TYPE_TOUCH);
        assertEquals(0, mDismissed);
    }

    @Test
    public void aDownwardFlickOnTheListLeaves() {
        pull(-120);
        assertTrue(mRoot.onNestedPreFling(mList, 0, -20_000));
        mRoot.onStopNestedScroll(mList, ViewCompat.TYPE_TOUCH);
        assertEquals(1, mDismissed);
    }

    @Test
    public void aSheetSlidingInOrOutIgnoresTheFinger() {
        mRoot.setDraggable(false);
        pull(-400);
        mRoot.onStopNestedScroll(mList, ViewCompat.TYPE_TOUCH);
        assertEquals(0f, mSheet.getTranslationY(), 0.01f);
        assertEquals(0, mDismissed);
    }

    private void pull(int dyUnconsumed) {
        mRoot.onNestedScrollAccepted(mSheet, mList, ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH);
        mRoot.onNestedScroll(mList, 0, 0, 0, dyUnconsumed, ViewCompat.TYPE_TOUCH, new int[2]);
    }

    private void touch(long time, int action, float y) {
        MotionEvent event = MotionEvent.obtain(0, time, action, 500, y, 0);
        mRoot.dispatchTouchEvent(event);
        event.recycle();
    }
}
