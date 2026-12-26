package com.newtube.mobile.ui.common;

import android.content.Context;
import android.text.SpannableStringBuilder;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.AttributeSet;

import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatTextView;

import java.util.ArrayList;
import java.util.List;

/**
 * NEWTUBE(meta-line): a "Channel • 1.2M views • 3 weeks ago" line that breaks between its parts
 * only. A plain TextView started its second line with the separator or split "3 weeks / ago", and cut
 * a lone line inside a word. Here a line that is full ends without a separator, and a part that has
 * no line left is dropped whole. {@link #getText()} stays the whole text.
 */
public final class MetaTextView extends AppCompatTextView {
    @Nullable private CharSequence mFull;
    private boolean mFolding;

    public MetaTextView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    public void setText(CharSequence text, BufferType type) {
        if (!mFolding) {
            mFull = text != null ? text : "";
        }
        super.setText(text, type);
        if (!mFolding) {
            requestLayout(); // a TextView of a fixed width may skip it, and the fold is made in onMeasure
        }
    }

    @Override
    public CharSequence getText() {
        return mFull != null ? mFull : super.getText();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        CharSequence text = getText();
        if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            int size = Math.min(MeasureSpec.getSize(widthMeasureSpec), getMaxWidth() >= 0 ? getMaxWidth() : Integer.MAX_VALUE);
            int width = size - getCompoundPaddingLeft() - getCompoundPaddingRight();
            text = fold(text, getPaint(), width, getMaxLines());
        }
        if (!TextUtils.equals(text, super.getText())) {
            mFolding = true;
            setText(text);
            mFolding = false;
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    static CharSequence fold(CharSequence text, TextPaint paint, int width, int maxLines) {
        if (width <= 0 || maxLines <= 0 || fits(text, paint, width)) {
            return text;
        }
        List<CharSequence> parts = new ArrayList<>();
        int start = 0;
        for (int dot; (dot = TextUtils.indexOf(text, MetaSeparator.DOT, start)) >= 0;
                start = dot + MetaSeparator.DOT.length()) {
            parts.add(text.subSequence(start, dot));
        }
        parts.add(text.subSequence(start, text.length()));
        if (parts.size() == 1) {
            return text;
        }

        SpannableStringBuilder folded = new SpannableStringBuilder();
        CharSequence line = parts.get(0);
        int lines = 1;
        for (CharSequence part : parts.subList(1, parts.size())) {
            CharSequence longer = TextUtils.concat(line, MetaSeparator.DOT, part);
            if (fits(longer, paint, width)) {
                line = longer;
            } else if (lines < maxLines) {
                folded.append(TextUtils.ellipsize(line, paint, width, TextUtils.TruncateAt.END)).append('\n');
                line = part;
                lines++;
            } else {
                break;
            }
        }
        return folded.append(line);
    }

    private static boolean fits(CharSequence text, TextPaint paint, int width) {
        return Math.ceil(paint.measureText(text, 0, text.length())) <= width;
    }
}
