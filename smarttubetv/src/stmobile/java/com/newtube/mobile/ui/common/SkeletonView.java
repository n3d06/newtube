package com.newtube.mobile.ui.common;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.annotation.LayoutRes;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * NEWTUBE(skeleton): grey blocks where content is still loading, like YouTube's. It lies on top of
 * the real views with the page's own background, so they fill in unseen and show in one fade. The
 * blocks breathe meanwhile. They are either its only child in the layout, or {@code skeletonRow}
 * repeated {@code skeletonRows} times (under {@code skeletonHeader}, in the columns of the cards
 * with {@code skeletonGrid}), made when first shown and cut off at the bottom edge.
 */
public class SkeletonView extends FrameLayout {
    private static final int ROWS = 8;
    private static final long PULSE_MS = 800;
    private static final float PULSE_ALPHA = 0.5f;
    private static final long REVEAL_MS = 220;

    @LayoutRes private int mRow;
    @LayoutRes private final int mHeader;
    private final int mRows;
    private final boolean mGrid;
    @Nullable private LinearLayout mList;
    private int mColumns;
    @Nullable private ObjectAnimator mPulse;
    @Nullable private ObjectAnimator mFade;
    private boolean mLoading;

    public SkeletonView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        TypedArray values = context.obtainStyledAttributes(attrs, R.styleable.SkeletonView);
        mRow = values.getResourceId(R.styleable.SkeletonView_skeletonRow, 0);
        mHeader = values.getResourceId(R.styleable.SkeletonView_skeletonHeader, 0);
        mRows = values.getInt(R.styleable.SkeletonView_skeletonRows, ROWS);
        mGrid = values.getBoolean(R.styleable.SkeletonView_skeletonGrid, false);
        values.recycle();
        // Real buttons under it cannot be tapped yet; a list under it is empty and may be pulled.
        setClickable(mRow == 0);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        setVisibility(GONE);
    }

    public boolean isLoading() {
        return mLoading;
    }

    /** The shape of what is loading now, for a list that shows different things. */
    public void setRow(@LayoutRes int row) {
        if (mRow != row) {
            mRow = row;
            mColumns = 0;
            if (mLoading) {
                buildRows();
            }
        }
    }

    public void show() {
        if (mLoading) {
            return;
        }
        mLoading = true;
        if (mFade != null) {
            mFade.cancel();
        }
        buildRows();
        setAlpha(1f);
        setVisibility(VISIBLE);
    }

    /** Nothing comes in its place (an error, an empty list): go at once. */
    public void hide() {
        if (mLoading) {
            mLoading = false;
            setVisibility(GONE);
        }
    }

    /** The content under it is in: fade away over it, or just go when nobody sees it. */
    public void reveal() {
        if (mLoading) {
            mLoading = false;
            fade();
        }
    }

    /**
     * For a list: show, or leave once {@code list} has laid out its first rows (at once when it has
     * none).
     */
    public void setLoading(boolean loading, boolean hasContent, RecyclerView list) {
        if (loading) {
            show();
        } else if (!hasContent) {
            hide();
        } else if (mLoading) {
            mLoading = false;
            FirstRows.whenLaidOut(list, rowsAbove(), () -> {
                if (!mLoading) {
                    fade();
                }
            });
        }
    }

    /** Rows of the list that stay in sight above this: they are not what it waits for. */
    int rowsAbove() {
        return 0;
    }

    private void fade() {
        if (!isShown()) {
            setVisibility(GONE);
            return;
        }
        // Not animate(): a tab swipe moves this view with that.
        mFade = ObjectAnimator.ofFloat(this, View.ALPHA, 0f);
        mFade.setDuration(REVEAL_MS);
        mFade.setInterpolator(Motion.STANDARD);
        mFade.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (!mLoading) {
                    setVisibility(GONE);
                }
            }
        });
        mFade.start();
    }

    private void buildRows() {
        int columns = mGrid ? MobileGrid.computeSpanCount(getContext()) : 1;
        if (mRow == 0 || mColumns == columns) {
            return;
        }
        mColumns = columns;
        if (mList == null) {
            mList = new LinearLayout(getContext());
            mList.setOrientation(LinearLayout.VERTICAL);
            addView(mList, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }
        mList.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(getContext());
        if (mHeader != 0) {
            inflater.inflate(mHeader, mList);
        }
        int gap = getResources().getDimensionPixelSize(R.dimen.mobile_card_spacing);
        for (int i = 0; i < mRows; i++) {
            if (columns == 1) {
                inflater.inflate(mRow, mList);
                continue;
            }
            LinearLayout line = new LinearLayout(getContext());
            for (int column = 0; column < columns; column++) {
                View card = inflater.inflate(mRow, line, false);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
                params.setMargins(gap, gap, gap, 0);
                line.addView(card, params);
            }
            mList.addView(line);
        }
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (mLoading) {
            buildRows();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        if (mList != null) { // whole rows, the last ones cut off: not squeezed into the height left
            mList.measure(MeasureSpec.makeMeasureSpec(
                    Math.max(0, getMeasuredWidth() - getPaddingLeft() - getPaddingRight()), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        }
    }

    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        if (mPulse != null) {
            mPulse.cancel();
            mPulse = null;
        }
        View blocks = getChildAt(0);
        if (blocks == null) {
            return;
        }
        blocks.setAlpha(1f);
        if (isVisible) {
            mPulse = ObjectAnimator.ofFloat(blocks, View.ALPHA, 1f, PULSE_ALPHA);
            mPulse.setDuration(PULSE_MS);
            mPulse.setRepeatMode(ValueAnimator.REVERSE);
            mPulse.setRepeatCount(ValueAnimator.INFINITE);
            mPulse.start();
        }
    }
}
