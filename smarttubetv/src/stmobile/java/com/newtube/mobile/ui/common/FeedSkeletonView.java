package com.newtube.mobile.ui.common;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

/** The skeleton over a list of cards that has nothing to show yet; makes its cards meanwhile. */
public final class FeedSkeletonView extends SkeletonView {
    private static final int WARM_CARDS = 4;

    private final Drawable mPage;
    @Nullable
    private Runnable mWarmNext;

    public FeedSkeletonView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mPage = getBackground();
    }

    /** What stays in sight at the top (the channel row): the blocks start below it. */
    public void setSpaceAbove(int px) {
        if (px != getPaddingTop()) {
            setBackground(new InsetDrawable(mPage, 0, px, 0, 0));
            setPadding(0, px, 0, 0);
        }
    }

    @Override
    int rowsAbove() {
        return getPaddingTop() > 0 ? 1 : 0;
    }

    /**
     * Cards were all inflated in the frame their content landed in, which froze the screen. One a
     * frame instead, from the first time this shows until {@code grid} has enough.
     */
    public void warmUp(RecyclerView grid, RecyclerView.Adapter<?> adapter, int viewType) {
        mWarmNext = () -> {
            RecyclerView.RecycledViewPool pool = grid.getRecycledViewPool();
            if (!isShown()) {
                return; // goes on when it shows again
            }
            if (grid.getChildCount() > 0 || pool.getRecycledViewCount(viewType) >= WARM_CARDS) {
                mWarmNext = null;
                return;
            }
            pool.putRecycledView(adapter.createViewHolder(grid, viewType));
            postOnAnimation(mWarmNext);
        };
    }

    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        if (mWarmNext != null) {
            removeCallbacks(mWarmNext);
            if (isVisible) {
                postOnAnimation(mWarmNext);
            }
        }
    }
}
