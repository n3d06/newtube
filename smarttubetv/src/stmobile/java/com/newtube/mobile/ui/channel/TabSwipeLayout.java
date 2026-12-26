package com.newtube.mobile.ui.channel;

import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

/**
 * NEWTUBE(channel-tabs): a sideways swipe over the list moves to the tab beside. The tabs share one
 * list, so its content follows the finger, leaves, and comes in from the other side as the next tab's.
 */
public final class TabSwipeLayout extends FrameLayout {
    public interface Listener {
        /** Whether there is a tab {@code step} (1 = next, -1 = previous) from the current one. */
        boolean hasTab(int step);

        void onTabSwiped(int step);
    }

    private static final long OUT_MS = 110;
    private static final long IN_MS = 220;
    private static final float TURN_SHARE = 0.25f;
    private static final float FLICK_DP_PER_S = 500f;
    /** How much of the finger's way the content goes where there is no tab. */
    private static final float EDGE_SHARE = 0.15f;

    private final int mTouchSlop;
    private final float mDensity;
    @Nullable
    private Listener mListener;
    @Nullable
    private VelocityTracker mVelocity;
    private float mDownX;
    private float mDownY;
    private boolean mUndecided;
    private boolean mDragging;
    private boolean mMoving;

    public TabSwipeLayout(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        mDensity = getResources().getDisplayMetrics().density;
    }

    public void setListener(@Nullable Listener listener) {
        mListener = listener;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mDownX = ev.getX();
                mDownY = ev.getY();
                mDragging = false;
                mUndecided = mListener != null && !mMoving && (mListener.hasTab(1) || mListener.hasTab(-1));
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                mUndecided = false;
                break;
            case MotionEvent.ACTION_MOVE: {
                float dx = ev.getX() - mDownX;
                float dy = ev.getY() - mDownY;
                if (mUndecided && Math.max(Math.abs(dx), Math.abs(dy)) > mTouchSlop) {
                    mUndecided = false;
                    // A post's row of pictures scrolls sideways itself.
                    if (Math.abs(dx) > 1.5f * Math.abs(dy)
                            && !scrollsSideways(this, (int) mDownX, (int) mDownY, dx > 0 ? -1 : 1)) {
                        mDragging = true;
                        mDownX = ev.getX();
                        mVelocity = VelocityTracker.obtain();
                        mVelocity.addMovement(ev);
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                }
                break;
            }
        }
        return mDragging;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (!mDragging || mVelocity == null) {
            return super.onTouchEvent(ev);
        }
        mVelocity.addMovement(ev);
        float dx = ev.getX() - mDownX;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                shift(hasTab(dx) ? dx : dx * EDGE_SHARE);
                break;
            case MotionEvent.ACTION_UP: {
                mVelocity.computeCurrentVelocity(1000);
                float speed = mVelocity.getXVelocity();
                boolean flick = Math.abs(speed) > FLICK_DP_PER_S * mDensity;
                // A flick back towards where the finger started changes its mind.
                boolean turn = flick ? speed > 0 == dx > 0 : Math.abs(dx) > getWidth() * TURN_SHARE;
                endDrag();
                if (turn && hasTab(dx)) {
                    turn(dx);
                } else {
                    settle();
                }
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                endDrag();
                settle();
                break;
        }
        return true;
    }

    private void endDrag() {
        mDragging = false;
        if (mVelocity != null) {
            mVelocity.recycle();
            mVelocity = null;
        }
    }

    private int step(float dx) {
        return dx < 0 == (getLayoutDirection() == LAYOUT_DIRECTION_LTR) ? 1 : -1;
    }

    private boolean hasTab(float dx) {
        return dx != 0 && mListener != null && mListener.hasTab(step(dx));
    }

    private void turn(float dx) {
        mMoving = true;
        float side = dx < 0 ? -getWidth() : getWidth();
        animateTo(side, OUT_MS, () -> {
            if (mListener != null) {
                mListener.onTabSwiped(step(dx));
            }
            shift(-side);
            // Next frame: the new tab's cards are laid out by then.
            post(this::settle);
        });
    }

    private void settle() {
        mMoving = true;
        animateTo(0f, IN_MS, () -> mMoving = false);
    }

    private void shift(float x) {
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).setTranslationX(x);
        }
    }

    private void animateTo(float x, long ms, Runnable end) {
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).animate().translationX(x).setDuration(ms)
                    .setInterpolator(new FastOutSlowInInterpolator()).withEndAction(i == 0 ? end : null).start();
        }
    }

    private static boolean scrollsSideways(View view, int x, int y, int direction) {
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            Rect bounds = new Rect();
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                View child = group.getChildAt(i);
                child.getHitRect(bounds);
                int inX = x + group.getScrollX();
                int inY = y + group.getScrollY();
                if (child.getVisibility() == VISIBLE && bounds.contains(inX, inY)
                        && scrollsSideways(child, inX - bounds.left, inY - bounds.top, direction)) {
                    return true;
                }
            }
        }
        return view.canScrollHorizontally(direction);
    }
}
