package com.newtube.mobile.ui.playback;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

/**
 * NEWTUBE(watch-meta): the "@handle  views • date  more" line. The views and date take what they need
 * next to a handle of up to {@link #HANDLE_DP}; the handle then gets all the room they leave, so it is
 * never cut beside an empty space, and "more" follows the text.
 */
public final class WatchLineLayout extends LinearLayout {
    private static final int HANDLE_DP = 130;

    public WatchLineLayout(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(HORIZONTAL);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        TextView handle = (TextView) getChildAt(0);
        TextView meta = (TextView) getChildAt(1);
        View more = getChildAt(2);
        int any = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);

        more.measure(any, any);
        int room = Math.max(0, MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight()
                - margins(handle) - margins(meta) - margins(more) - more.getMeasuredWidth());
        limit(handle, room);
        handle.measure(any, any);
        int held = Math.min(handle.getMeasuredWidth(),
                Math.round(HANDLE_DP * getResources().getDisplayMetrics().density));
        limit(meta, Math.max(0, room - held));
        meta.measure(MeasureSpec.makeMeasureSpec(meta.getMaxWidth(), MeasureSpec.AT_MOST), any);
        limit(handle, Math.max(0, room - meta.getMeasuredWidth()));

        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    private static void limit(TextView view, int width) {
        if (view.getMaxWidth() != width) {
            view.setMaxWidth(width);
        }
    }

    private static int margins(View view) {
        MarginLayoutParams params = (MarginLayoutParams) view.getLayoutParams();
        return params.getMarginStart() + params.getMarginEnd();
    }
}
