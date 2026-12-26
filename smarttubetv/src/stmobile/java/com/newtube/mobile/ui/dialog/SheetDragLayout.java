package com.newtube.mobile.ui.dialog;

import android.animation.ValueAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.NestedScrollingParent3;
import androidx.core.view.NestedScrollingParentHelper;
import androidx.core.view.ViewCompat;

import com.newtube.mobile.ui.common.Haptics;
import com.newtube.mobile.ui.common.Motion;

/**
 * NEWTUBE(sheet-drag): the root of {@link MobileAppDialogActivity}, which lets a finger pull its
 * sheet down like every BottomSheetDialog of the app: the sheet follows the finger pixel by pixel,
 * from its header or from a list already at its top (nested scrolling), and the scrim fades with it.
 * Let go past a quarter of its height, or on a downward flick, it leaves; otherwise it settles back.
 * Same limits and haptic click as the comments panel (CommentsPanelLayout).
 *
 * <p>The entrance and the exit stay the activity's: it switches dragging on once the sheet is up
 * and off when the sheet starts leaving.</p>
 */
public class SheetDragLayout extends FrameLayout implements NestedScrollingParent3 {

    interface Callback {
        /** The sheet was let go to leave; the rest of its way should take {@code durationMs}. */
        void onSheetDragDismissed(long durationMs);
    }

    private static final long SETTLE_MS = 250;
    private static final long FLICK_CLOSE_MIN_MS = 120;
    private static final float DISMISS_SHARE = 0.25f;
    /** A release faster than this (dp per second, downward) closes the sheet... */
    private static final float FLICK_DP_PER_S = 600f;
    /** ...once it has moved at least this far. */
    private static final float FLICK_MIN_DP = 12f;
    private static final float HAPTIC_HYSTERESIS_DP = 12f;

    private final NestedScrollingParentHelper mParentHelper = new NestedScrollingParentHelper(this);
    private final int mTouchSlop;
    private final float mDensity;

    private View mSheet;
    private View mScrim;
    private View mList;
    private Callback mCallback;

    private boolean mDraggable;
    /** The finger on screen has moved the sheet: letting go decides where it goes. */
    private boolean mDragged;
    /** The dragged sheet is past the line where letting go closes it. */
    private boolean mDismissArmed;
    @Nullable
    private ValueAnimator mSettle;

    private int mActivePointerId = MotionEvent.INVALID_POINTER_ID;
    private boolean mHeaderDown;
    private boolean mHeaderDragging;
    private float mDownX;
    private float mDownY;
    private float mDragStartOffset;
    @Nullable
    private VelocityTracker mVelocityTracker;

    private float mNestedFlingDown;

    public SheetDragLayout(@NonNull Context context) {
        this(context, null);
    }

    public SheetDragLayout(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        mDensity = getResources().getDisplayMetrics().density;
    }

    /** Everything of {@code sheet} above {@code list} is its header. */
    void setUp(View sheet, View scrim, View list, Callback callback) {
        mSheet = sheet;
        mScrim = scrim;
        mList = list;
        mCallback = callback;
    }

    /** Off while the sheet slides in or out: its position is the activity's then. */
    void setDraggable(boolean draggable) {
        mDraggable = draggable;
        if (!draggable) {
            cancelSettle();
            endHeaderDrag();
            mDragged = false;
            mDismissArmed = false;
        }
    }

    // Position

    private float offset() {
        return mSheet.getTranslationY();
    }

    private void setOffset(float y) {
        mSheet.setTranslationY(y);
        int height = mSheet.getHeight();
        mScrim.setAlpha(height > 0 ? 1f - Math.min(1f, y / height) : 1f);
    }

    private void dragTo(float y) {
        cancelSettle();
        mDragged = true;
        setOffset(Math.max(0f, Math.min(mSheet.getHeight(), y)));
        // Back above the line by a margin before it disarms, so a finger resting on it never chatters.
        float line = mSheet.getHeight() * DISMISS_SHARE;
        boolean armed = offset() > (mDismissArmed ? line - HAPTIC_HYSTERESIS_DP * mDensity : line);
        if (armed != mDismissArmed) {
            mDismissArmed = armed;
            Haptics.threshold(this, armed);
        }
    }

    /** Let go while moving down at {@code velocity} px/s: leave or settle back. */
    private void release(float velocity) {
        float y = offset();
        boolean armed = mDismissArmed;
        mDragged = false;
        mDismissArmed = false;
        boolean flick = velocity > FLICK_DP_PER_S * mDensity && y > FLICK_MIN_DP * mDensity;
        if (!armed && !flick) {
            settle();
            return;
        }
        if (!armed) {
            Haptics.threshold(this, true); // flicked away before the line: the click it skipped
        }
        long ms = Motion.EXIT_MS;
        if (velocity > 0) { // the rest of the way at the finger's pace
            ms = Math.max(FLICK_CLOSE_MIN_MS, Math.min(ms, (long) ((mSheet.getHeight() - y) / velocity * 1000f)));
        }
        mCallback.onSheetDragDismissed(ms);
    }

    private void settle() {
        cancelSettle();
        if (offset() <= 0f) {
            return;
        }
        mSettle = ValueAnimator.ofFloat(offset(), 0f);
        mSettle.setDuration(SETTLE_MS);
        mSettle.setInterpolator(Motion.STANDARD);
        mSettle.addUpdateListener(a -> setOffset((float) a.getAnimatedValue()));
        mSettle.start();
    }

    private void cancelSettle() {
        if (mSettle != null) {
            mSettle.cancel();
            mSettle = null;
        }
    }

    // Header drag (one tracked pointer; a second finger taking over is rebased, not a jump)

    private boolean isInHeader(MotionEvent ev) {
        float top = mSheet.getTop() + offset();
        return ev.getX() >= mSheet.getLeft() && ev.getX() <= mSheet.getRight()
                && ev.getY() >= top && ev.getY() < top + mList.getTop();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mHeaderDragging = false;
                mHeaderDown = mSheet != null && isInHeader(ev);
                mActivePointerId = ev.getPointerId(0);
                mDownX = ev.getX();
                mDownY = ev.getY();
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                mHeaderDown = false; // two fingers before it moved: not a drag
                break;
            case MotionEvent.ACTION_MOVE: {
                int index = mHeaderDown && mDraggable ? ev.findPointerIndex(mActivePointerId) : -1;
                if (index >= 0) {
                    float dy = ev.getY(index) - mDownY;
                    if (Math.abs(dy) > mTouchSlop && Math.abs(dy) > Math.abs(ev.getX(index) - mDownX)) {
                        mHeaderDragging = true;
                        mDownY = ev.getY(index);
                        cancelSettle();
                        mDragStartOffset = offset();
                        mVelocityTracker = VelocityTracker.obtain();
                        mVelocityTracker.addMovement(ev);
                        return true;
                    }
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                mHeaderDown = false;
                break;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (!mHeaderDragging) {
            return super.onTouchEvent(ev);
        }
        mVelocityTracker.addMovement(ev);
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_MOVE: {
                int index = ev.findPointerIndex(mActivePointerId);
                if (index >= 0) {
                    dragTo(mDragStartOffset + ev.getY(index) - mDownY);
                }
                break;
            }
            case MotionEvent.ACTION_POINTER_UP: {
                int up = ev.getActionIndex();
                if (ev.getPointerId(up) == mActivePointerId) {
                    int next = up == 0 ? 1 : 0;
                    mActivePointerId = ev.getPointerId(next);
                    mDownY = ev.getY(next);
                    mDragStartOffset = offset();
                    mVelocityTracker.clear();
                }
                break;
            }
            case MotionEvent.ACTION_UP: {
                mVelocityTracker.computeCurrentVelocity(1000);
                float velocity = mVelocityTracker.getYVelocity(mActivePointerId);
                endHeaderDrag();
                release(velocity);
                break;
            }
            case MotionEvent.ACTION_CANCEL: // taken away, not let go: no decision was made
                endHeaderDrag();
                mDragged = false;
                mDismissArmed = false;
                settle();
                break;
        }
        return true;
    }

    private void endHeaderDrag() {
        mHeaderDown = false;
        mHeaderDragging = false;
        mActivePointerId = MotionEvent.INVALID_POINTER_ID;
        if (mVelocityTracker != null) {
            mVelocityTracker.recycle();
            mVelocityTracker = null;
        }
    }

    // Pulling the list down from its top (nested scrolling from the RecyclerView)

    @Override
    public boolean onStartNestedScroll(@NonNull View child, @NonNull View target, int axes, int type) {
        return type == ViewCompat.TYPE_TOUCH && (axes & ViewCompat.SCROLL_AXIS_VERTICAL) != 0;
    }

    @Override
    public void onNestedScrollAccepted(@NonNull View child, @NonNull View target, int axes, int type) {
        mParentHelper.onNestedScrollAccepted(child, target, axes, type);
        mNestedFlingDown = 0f;
    }

    @Override
    public void onNestedPreScroll(@NonNull View target, int dx, int dy, @NonNull int[] consumed, int type) {
        // Finger moving back up while the sheet is pulled down: raise the sheet before the list scrolls.
        if (!mDraggable || type != ViewCompat.TYPE_TOUCH || dy <= 0 || offset() <= 0f) {
            return;
        }
        int taken = (int) Math.min(dy, Math.ceil(offset()));
        dragTo(offset() - taken);
        consumed[1] = taken;
    }

    @Override
    public void onNestedScroll(@NonNull View target, int dxConsumed, int dyConsumed, int dxUnconsumed,
                               int dyUnconsumed, int type, @NonNull int[] consumed) {
        // The list is at its top and the finger keeps pulling down: the sheet follows it.
        if (!mDraggable || type != ViewCompat.TYPE_TOUCH || dyUnconsumed >= 0) {
            return;
        }
        dragTo(offset() - dyUnconsumed);
        consumed[1] += dyUnconsumed;
    }

    @Override
    public void onNestedScroll(@NonNull View target, int dxConsumed, int dyConsumed, int dxUnconsumed,
                               int dyUnconsumed, int type) {
        onNestedScroll(target, dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, type, new int[2]);
    }

    @Override
    public boolean onNestedPreFling(@NonNull View target, float velocityX, float velocityY) {
        if (mDragged && offset() > 0f) {
            mNestedFlingDown = -velocityY; // the flick is the pulled sheet's, not the list's
            return true;
        }
        return false;
    }

    @Override
    public void onStopNestedScroll(@NonNull View target, int type) {
        mParentHelper.onStopNestedScroll(target, type);
        if (type == ViewCompat.TYPE_TOUCH && mDragged && mDraggable) {
            release(mNestedFlingDown);
        }
    }

    @Override
    public int getNestedScrollAxes() {
        return mParentHelper.getNestedScrollAxes();
    }
}
