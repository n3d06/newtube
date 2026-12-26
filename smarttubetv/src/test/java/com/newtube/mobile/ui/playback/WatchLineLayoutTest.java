package com.newtube.mobile.ui.playback;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.newtube.mobile.ui.common.MetaTextView;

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
@Config(sdk = 34, application = Application.class)
public class WatchLineLayoutTest {
    @Test
    public void theHandleGetsTheRoomADroppedDateLeaves() {
        Application context = RuntimeEnvironment.getApplication();
        WatchLineLayout line = new WatchLineLayout(context, null);
        TextView handle = new TextView(context);
        MetaTextView meta = new MetaTextView(context, null);
        TextView more = new TextView(context);
        for (TextView view : new TextView[] {handle, meta, more}) {
            view.setMaxLines(1);
            line.addView(view, new ViewGroup.LayoutParams(-2, -2));
        }
        handle.setText("@a_channel_with_quite_a_long_handle_that_cannot_fit");
        meta.setText("4.4K views • 3 weeks ago or even longer");
        more.setText("more");
        line.measure(View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY), 0);
        line.layout(0, 0, 320, line.getMeasuredHeight());

        assertEquals("4.4K views", meta.getLayout().getText().toString());
        assertTrue(handle.getWidth() > 130);
        assertEquals(320, more.getRight());
        assertEquals(more.getPaint().measureText("more"), more.getWidth(), 1f);
    }
}
