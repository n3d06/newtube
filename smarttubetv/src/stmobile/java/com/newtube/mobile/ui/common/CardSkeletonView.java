package com.newtube.mobile.ui.common;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * NEWTUBE(skeleton): a loading skeleton made of the very card layout it stands in for
 * ({@code app:skeletonCard}), with bars where the text goes. Hand-drawn blocks drifted from the
 * cards (thumbnail margins, height and corners, one title line, a fixed text size, one column in
 * landscape); the card's own layout cannot. {@code app:skeletonGrid} = as many columns as the feed.
 *
 * <p>The cards are inflated the first time the skeleton shows: a start that paints cached cards
 * never pays for them.</p>
 */
public class CardSkeletonView extends ShimmerLinearLayout {
    private static final int ROWS = 3;

    private final int mCardLayout;
    private final boolean mIsGrid;
    private boolean mAvatarsShown;
    private int mColumns; // 0 = not built yet

    public CardSkeletonView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        TypedArray values = context.obtainStyledAttributes(attrs, R.styleable.CardSkeletonView);
        mCardLayout = values.getResourceId(R.styleable.CardSkeletonView_skeletonCard, 0);
        mIsGrid = values.getBoolean(R.styleable.CardSkeletonView_skeletonGrid, false);
        values.recycle();
    }

    @Override
    public void setVisibility(int visibility) {
        if (visibility == VISIBLE && mColumns == 0) {
            build(mIsGrid ? MobileGrid.computeSpanCount(getContext()) : 1);
        }
        super.setVisibility(visibility);
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        int columns = mIsGrid ? MobileGrid.computeSpanCount(newConfig) : 1;
        if (mColumns != 0 && mColumns != columns) {
            build(columns);
        }
    }

    /** Whether the cards that will come show their channel's avatar. */
    public void setAvatarsShown(boolean shown) {
        mAvatarsShown = shown;
        for (int row = 0; row < getChildCount(); row++) {
            ViewGroup cards = (ViewGroup) getChildAt(row);
            for (int i = 0; i < cards.getChildCount(); i++) {
                applyAvatar(cards.getChildAt(i));
            }
        }
    }

    private void applyAvatar(View card) {
        View avatar = card.findViewById(R.id.video_channel_avatar);
        if (avatar != null) {
            avatar.setVisibility(mAvatarsShown ? VISIBLE : GONE);
        }
    }

    private void build(int columns) {
        mColumns = columns;
        removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(getContext());
        for (int i = 0; i < ROWS; i++) {
            LinearLayout row = new LinearLayout(getContext());
            row.setBaselineAligned(false);
            row.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            for (int column = 0; column < columns; column++) {
                View card = inflater.inflate(mCardLayout, row, false);
                LayoutParams params = (LayoutParams) card.getLayoutParams();
                params.width = 0;
                params.weight = 1;
                toGhost(card);
                applyAvatar(card);
                row.addView(card, params);
            }
            addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }
    }

    private static void toGhost(View card) {
        card.setClickable(false); // a pull to refresh starts on it
        card.setFocusable(false);
        View overflow = card.findViewById(R.id.video_overflow);
        if (overflow != null) {
            overflow.setVisibility(INVISIBLE); // keeps the text's width
        }
        bars(card, R.id.video_title, 1f, 0.6f);
        bars(card, R.id.video_meta, 0.7f);
        bars(card, R.id.related_title, 1f, 0.6f);
        bars(card, R.id.related_subtitle, 0.7f);
    }

    /** As many empty lines as {@code widths}, each with a bar over that share of the line. */
    private static void bars(View card, int id, float... widths) {
        TextView text = card.findViewById(id);
        if (text != null) {
            StringBuilder lines = new StringBuilder();
            for (int i = 1; i < widths.length; i++) {
                lines.append('\n');
            }
            text.setText(lines);
            text.setBackground(new TextBarsDrawable(text, widths));
        }
    }
}
