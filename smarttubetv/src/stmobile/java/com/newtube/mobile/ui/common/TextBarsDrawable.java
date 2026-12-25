package com.newtube.mobile.ui.common;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * NEWTUBE(skeleton): a bar in the place of each line of a TextView. Placed by the view's own line
 * metrics, so the bars follow its text size, line spacing and the phone's font size.
 */
final class TextBarsDrawable extends Drawable {
    /** Bar height as a share of the text size: about that of the capitals it stands for. */
    private static final float HEIGHT = 0.75f;

    private final TextView mText;
    private final float[] mWidths;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect mLine = new Rect();

    TextBarsDrawable(TextView text, float[] widths) {
        mText = text;
        mWidths = widths;
        mPaint.setColor(ContextCompat.getColor(text.getContext(), R.color.mobile_color_placeholder));
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        if (mText.getLayout() == null) {
            return;
        }
        float height = mText.getTextSize() * HEIGHT;
        boolean rtl = mText.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int lines = Math.min(mWidths.length, mText.getLineCount());
        for (int i = 0; i < lines; i++) {
            int baseline = mText.getLineBounds(i, mLine);
            float width = mLine.width() * mWidths[i];
            float left = rtl ? mLine.right - width : mLine.left;
            canvas.drawRoundRect(left, baseline - height, left + width, baseline,
                    height / 3, height / 3, mPaint);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        mPaint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        mPaint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
