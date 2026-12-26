package com.newtube.mobile.ui.common;

import static org.junit.Assert.assertEquals;

import android.text.TextPaint;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, application = android.app.Application.class)
public class MetaTextViewTest {
    private static final String TEXT = "MixiGaming • 910 N views • Streamed 7 hours ago";
    private final TextPaint paint = new TextPaint();

    @Test
    public void linesBreakBetweenPartsAndNeverStartWithADot() {
        assertEquals(TEXT, fold(TEXT, 2));
        assertEquals("MixiGaming • 910 N views\nStreamed 7 hours ago", fold("MixiGaming • 910 N views •", 2));
        assertEquals("MixiGaming • 910 N views", fold("MixiGaming • 910 N views •", 1));
    }

    @Test
    public void theWholeTextStaysReadable() {
        MetaTextView view = new MetaTextView(RuntimeEnvironment.getApplication(), null);
        view.setLayoutParams(new ViewGroup.LayoutParams(-1, -2));
        view.setMaxLines(1);
        view.setText(TEXT);
        int width = (int) Math.ceil(view.getPaint().measureText("MixiGaming • 910 N views •"));
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), 0);
        assertEquals("MixiGaming • 910 N views", view.getLayout().getText().toString());
        assertEquals(TEXT, view.getText().toString());
        view.measure(View.MeasureSpec.makeMeasureSpec(width * 3, View.MeasureSpec.EXACTLY), 0);
        assertEquals(TEXT, view.getLayout().getText().toString());
    }

    /** A card of a fixed width that is used again for another video. */
    @Test
    public void aNewTextOfTheSameHeightIsFoldedToo() {
        MetaTextView view = new MetaTextView(RuntimeEnvironment.getApplication(), null);
        int width = (int) Math.ceil(view.getPaint().measureText("MixiGaming • 910 N views •"));
        view.setLayoutParams(new ViewGroup.LayoutParams(width, -2));
        view.setMaxLines(2);
        for (String text : new String[] {TEXT, "PewPew • 12 N views • Streamed 9 hours ago"}) {
            view.setText(text);
            if (view.isLayoutRequested()) {
                view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), 0);
                view.layout(0, 0, width, view.getMeasuredHeight());
            }
            assertEquals(text.replace("views • ", "views\n"), view.getLayout().getText().toString());
        }
    }

    /** As wide as {@code room}. */
    private String fold(String room, int maxLines) {
        return MetaTextView.fold(TEXT, paint, (int) Math.ceil(paint.measureText(room)), maxLines).toString();
    }
}
