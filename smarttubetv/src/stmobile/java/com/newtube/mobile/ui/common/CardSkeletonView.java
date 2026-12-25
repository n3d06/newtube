package com.newtube.mobile.ui.common;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AnimationUtils;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.List;

/**
 * NEWTUBE(skeleton): a loading skeleton placed by the very card layout it stands in for
 * ({@code app:skeletonCard}), with bars where the text goes. Hand-drawn blocks drifted from the
 * cards (thumbnail margins, height and corners, one title line, a fixed text size, one column in
 * landscape); the card's own layout cannot. {@code app:skeletonGrid} = as many columns as the feed.
 *
 * <p>One card is inflated as a template, when the skeleton is first measured (so never while it is
 * GONE), and only measured: it is no child of this view. What is drawn, on every frame of the
 * shimmer, is a few round rects per card. Three real cards inside a shimmering layer stuttered.</p>
 */
public class CardSkeletonView extends ShimmerLinearLayout {
    private static final int ROWS = 3;
    /** What a phone shows at once, and the next card (a RecycledViewPool keeps 5 of a type). */
    private static final int WARM_CARDS = 4;
    /** Bar height as a share of the text size: about that of the capitals it stands for. */
    private static final float BAR_HEIGHT = 0.75f;

    private final int mCardLayout;
    private final boolean mIsGrid;
    private final Paint mBlockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** One card's blocks, from its cell's top-left corner. */
    private final List<Block> mBlocks = new ArrayList<>();
    /** The channel row's blocks, from this view's content corner; empty without the row. */
    private final List<Block> mChannelBlocks = new ArrayList<>();
    private int mChannelsHeight;
    private boolean mChannelsShown;
    private int mSpaceAbove;
    private boolean mAvatarsShown;
    @Nullable private View mCard;
    private int mColumns = 1;
    private int mCellWidth;
    private int mCellHeight;
    /** Makes one more of the list's cards ahead of its content; false = enough of them. */
    @Nullable private Condition mWarmUp;
    private final Runnable mWarmNext = this::warmNext;
    private long mLightFrom;

    public CardSkeletonView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setLayerType(LAYER_TYPE_NONE, null); // the light is drawn on the blocks themselves
        TypedArray values = context.obtainStyledAttributes(attrs, R.styleable.CardSkeletonView);
        mCardLayout = values.getResourceId(R.styleable.CardSkeletonView_skeletonCard, 0);
        mIsGrid = values.getBoolean(R.styleable.CardSkeletonView_skeletonGrid, false);
        values.recycle();
    }

    /** Whether the cards that will come show their channel's avatar. */
    public void setAvatarsShown(boolean shown) {
        if (mAvatarsShown != shown) {
            mAvatarsShown = shown;
            requestLayout();
        }
    }

    /** Whether the row of subscribed channels will stand above the cards. */
    public void setChannelsShown(boolean shown) {
        if (mChannelsShown != shown || mSpaceAbove != 0) {
            mChannelsShown = shown;
            mSpaceAbove = 0;
            requestLayout();
        }
    }

    /** The real channel row is up and stays: leave its height free and draw the cards below it. */
    public void setSpaceAbove(int px) {
        if (mSpaceAbove != px) {
            mSpaceAbove = px;
            requestLayout();
        }
    }

    /**
     * Make the cards of the {@code grid} this stands in for while it shows. They used to be inflated
     * all in the frame their content landed in, which froze the light mid-sweep. One card a frame,
     * right after the skeleton's first one and before its light sets off: nothing moves meanwhile.
     */
    public void warmUp(RecyclerView grid, RecyclerView.Adapter<?> adapter, int viewType) {
        mWarmUp = () -> {
            RecyclerView.RecycledViewPool pool = grid.getRecycledViewPool();
            if (grid.getChildCount() > 0 || pool.getRecycledViewCount(viewType) >= WARM_CARDS) {
                return false;
            }
            pool.putRecycledView(adapter.createViewHolder(grid, viewType));
            return true;
        };
        mLightFrom = -1;
    }

    private void warmNext() {
        if (mWarmUp != null && isShown() && mWarmUp.holds()) {
            postOnAnimation(mWarmNext);
            return;
        }
        mWarmUp = null;
        mLightFrom = AnimationUtils.currentAnimationTimeMillis();
        invalidate();
    }

    @Override
    protected long sweepClock() {
        long now = super.sweepClock();
        return mLightFrom < 0 ? -1 : now - mLightFrom;
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        mCard = null; // its text size and columns may differ
        requestLayout();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        placeBlocks(width - getPaddingLeft() - getPaddingRight());
        placeChannels(width - getPaddingLeft());
        int height = getPaddingTop() + mChannelsHeight + ROWS * mCellHeight + getPaddingBottom();
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        // no children
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        // Resolved every time: the player switches theme in place, without new views.
        mBlockPaint.setColor(ContextCompat.getColor(getContext(), R.color.mobile_color_placeholder));
        drawBlocks(canvas, mBlockPaint);
        if (mLightFrom < 0) {
            removeCallbacks(mWarmNext);
            postOnAnimation(mWarmNext);
        }
    }

    @Override
    protected void drawLight(Canvas canvas, Paint light) {
        drawBlocks(canvas, light);
    }

    private void drawBlocks(Canvas canvas, Paint paint) {
        for (Block block : mChannelBlocks) {
            RectF at = block.bounds;
            canvas.drawRoundRect(getPaddingLeft() + at.left, getPaddingTop() + at.top,
                    getPaddingLeft() + at.right, getPaddingTop() + at.bottom, block.radius, block.radius, paint);
        }
        for (int row = 0; row < ROWS; row++) {
            float top = getPaddingTop() + mChannelsHeight + row * mCellHeight;
            if (top >= getHeight()) {
                return;
            }
            for (int column = 0; column < mColumns; column++) {
                float left = getPaddingLeft() + column * mCellWidth;
                for (Block block : mBlocks) {
                    RectF at = block.bounds;
                    canvas.drawRoundRect(left + at.left, top + at.top, left + at.right, top + at.bottom,
                            block.radius, block.radius, paint);
                }
            }
        }
    }

    private void placeBlocks(int width) {
        mBlocks.clear();
        mColumns = mIsGrid ? MobileGrid.computeSpanCount(getContext()) : 1;
        mCellWidth = Math.max(0, width) / mColumns;
        if (mCard == null) {
            mCard = LayoutInflater.from(getContext()).inflate(mCardLayout, this, false);
            // As many empty lines as the text will have.
            setLines(R.id.video_title, "\n");
            setLines(R.id.related_title, "\n");
        }
        View avatar = mCard.findViewById(R.id.video_channel_avatar);
        if (avatar != null) {
            avatar.setVisibility(mAvatarsShown ? VISIBLE : GONE);
        }
        mCard.setLayoutDirection(getLayoutDirection());
        MarginLayoutParams margins = (MarginLayoutParams) mCard.getLayoutParams();
        int cardWidth = Math.max(0, mCellWidth - margins.leftMargin - margins.rightMargin);
        mCard.measure(MeasureSpec.makeMeasureSpec(cardWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        mCard.layout(margins.leftMargin, margins.topMargin, margins.leftMargin + cardWidth,
                margins.topMargin + mCard.getMeasuredHeight());
        mCellHeight = margins.topMargin + mCard.getMeasuredHeight() + margins.bottomMargin;

        addThumbnail(mCard.findViewById(R.id.video_thumbnail_frame));
        View related = mCard.findViewById(R.id.related_thumbnail);
        addThumbnail(related != null ? (View) related.getParent() : null);
        if (avatar != null && mAvatarsShown) {
            Rect at = boundsOf(avatar);
            mBlocks.add(new Block(new RectF(at), at.width() / 2f));
        }
        addBars(R.id.video_title, 1f, 0.6f);
        addBars(R.id.video_meta, 0.7f);
        addBars(R.id.related_title, 1f, 0.6f);
        addBars(R.id.related_subtitle, 0.7f);
    }

    private void placeChannels(int width) {
        mChannelBlocks.clear();
        mChannelsHeight = mSpaceAbove;
        if (!mChannelsShown || mSpaceAbove > 0) {
            return;
        }
        ViewGroup channel = (ViewGroup) LayoutInflater.from(getContext())
                .inflate(R.layout.item_subscribed_channel, this, false);
        TextView name = channel.findViewById(R.id.subscribed_channel_name);
        name.setText(" ");
        int cell = channel.getLayoutParams().width;
        channel.measure(MeasureSpec.makeMeasureSpec(cell, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        channel.layout(0, 0, cell, channel.getMeasuredHeight());
        mChannelsHeight = channel.getHeight();
        View avatar = channel.findViewById(R.id.subscribed_channel_avatar);
        float barHeight = name.getTextSize() * BAR_HEIGHT;
        float bottom = name.getTop() + name.getBaseline();
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        for (int left = 0; left < width; left += cell) {
            float x = rtl ? width - left - cell : left;
            mChannelBlocks.add(new Block(new RectF(x + avatar.getLeft(), avatar.getTop(),
                    x + avatar.getRight(), avatar.getBottom()), avatar.getWidth() / 2f));
            mChannelBlocks.add(new Block(new RectF(x + name.getLeft(), bottom - barHeight,
                    x + name.getRight(), bottom), barHeight / 3));
        }
    }

    private void setLines(int id, String lines) {
        TextView text = mCard.findViewById(id);
        if (text != null) {
            text.setText(lines);
        }
    }

    private void addThumbnail(@Nullable View frame) {
        if (frame != null) {
            mBlocks.add(new Block(new RectF(boundsOf(frame)), ((MaterialCardView) frame).getRadius()));
        }
    }

    /** A bar on each line of a text, over that share of the line; placed by the text's own metrics. */
    private void addBars(int id, float... widths) {
        TextView text = mCard.findViewById(id);
        if (text == null) {
            return;
        }
        Rect at = boundsOf(text);
        Rect line = new Rect();
        float height = text.getTextSize() * BAR_HEIGHT;
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        for (int i = 0; i < Math.min(widths.length, text.getLineCount()); i++) {
            float bottom = at.top + text.getLineBounds(i, line);
            float width = line.width() * widths[i];
            float left = at.left + (rtl ? line.right - width : line.left);
            mBlocks.add(new Block(new RectF(left, bottom - height, left + width, bottom), height / 3));
        }
    }

    private Rect boundsOf(View view) {
        Rect bounds = new Rect(0, 0, view.getWidth(), view.getHeight());
        ((ViewGroup) mCard).offsetDescendantRectToMyCoords(view, bounds);
        bounds.offset(mCard.getLeft(), mCard.getTop());
        return bounds;
    }

    @VisibleForTesting
    List<Block> blocks() {
        return mBlocks;
    }

    @VisibleForTesting
    List<Block> channelBlocks() {
        return mChannelBlocks;
    }

    @VisibleForTesting
    int columns() {
        return mColumns;
    }

    @VisibleForTesting
    int cellHeight() {
        return mCellHeight;
    }

    @VisibleForTesting
    boolean isInflated() {
        return mCard != null;
    }

    private interface Condition {
        boolean holds();
    }

    static final class Block {
        final RectF bounds;
        final float radius;

        Block(RectF bounds, float radius) {
            this.bounds = bounds;
            this.radius = radius;
        }
    }
}
