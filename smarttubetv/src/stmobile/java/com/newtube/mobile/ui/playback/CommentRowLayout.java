package com.newtube.mobile.ui.playback;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * NEWTUBE(comments-panel): a comment's row; while its "N replies" line shows, a thin line runs from
 * under the avatar down to it with a rounded elbow, as in YouTube's app.
 */
public class CommentRowLayout extends FrameLayout {
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mPath = new Path();
    private final Rect mRect = new Rect();
    private final float mDensity;
    private View mAvatar;
    private View mReplies;

    public CommentRowLayout(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mDensity = getResources().getDisplayMetrics().density;
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(mDensity);
        mPaint.setColor(ContextCompat.getColor(context, R.color.mobile_color_divider));
        setWillNotDraw(false);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        mAvatar = findViewById(R.id.comment_avatar);
        mReplies = findViewById(R.id.comment_replies);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        mPath.reset();
        if (mReplies.getVisibility() == VISIBLE) {
            place(mAvatar);
            float x = mRect.exactCenterX();
            float from = mRect.bottom + 4 * mDensity;
            place(mReplies);
            float y = mRect.exactCenterY();
            boolean rtl = ViewCompat.getLayoutDirection(this) == ViewCompat.LAYOUT_DIRECTION_RTL;
            // Ends 4dp short of the label.
            float end = rtl ? mRect.right - ViewCompat.getPaddingStart(mReplies) + 4 * mDensity
                    : mRect.left + ViewCompat.getPaddingStart(mReplies) - 4 * mDensity;
            mPath.moveTo(x, from);
            mPath.lineTo(x, Math.max(from, y - Math.abs(end - x)));
            mPath.quadTo(x, y, end, y);
        }
        invalidate();
    }

    private void place(View view) {
        mRect.set(0, 0, view.getWidth(), view.getHeight());
        offsetDescendantRectToMyCoords(view, mRect);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawPath(mPath, mPaint);
    }
}
