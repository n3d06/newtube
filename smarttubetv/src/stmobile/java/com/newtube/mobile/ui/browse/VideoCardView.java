package com.newtube.mobile.ui.browse;

import android.content.Context;
import android.content.res.Configuration;
import android.util.AttributeSet;
import android.view.ViewGroup;

import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.newtube.mobile.ui.common.MobileGrid;

/**
 * The root of item_video_card. In one column the thumbnail runs from edge to edge with square corners;
 * in several, cards stand apart and are rounded. The screens keep their views over a rotation, so the
 * card adapts itself instead of taking its margins from the layout file.
 */
public final class VideoCardView extends MaterialCardView {
    private int mColumns;

    public VideoCardView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        setColumns(MobileGrid.computeSpanCount(getContext())); // the layout params are set by now
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // A recycled card heard of no rotation. The grid measures it after this.
        setColumns(MobileGrid.computeSpanCount(getContext()));
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        setColumns(MobileGrid.computeSpanCount(newConfig));
    }

    private void setColumns(int columns) {
        ViewGroup.LayoutParams params = getLayoutParams();
        if (mColumns == columns || !(params instanceof MarginLayoutParams)) {
            return;
        }
        mColumns = columns;
        boolean single = columns == 1;
        int gap = getResources().getDimensionPixelSize(R.dimen.mobile_card_spacing);
        int side = single ? 0 : gap;
        ((MarginLayoutParams) params).setMargins(side, side, side,
                single ? getResources().getDimensionPixelSize(R.dimen.mobile_card_single_gap) : gap);
        setLayoutParams(params);
        MaterialCardView thumbnail = findViewById(R.id.video_thumbnail_frame);
        thumbnail.setRadius(single ? 0 : getResources().getDimension(R.dimen.mobile_card_corner_radius));
    }
}
