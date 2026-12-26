package com.newtube.mobile.ui.browse;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import android.app.Activity;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.widget.FrameLayout;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.liskovsoft.smartyoutubetv2.tv.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

/** The owner wants no ripple on the main screen's bars. */
@RunWith(RobolectricTestRunner.class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = 34, application = android.app.Application.class)
public class BarsWithoutRippleTest {
    @Test
    public void tabsAndTopButtonsHaveNoRipple() {
        Activity activity = Robolectric.buildActivity(Activity.class).get();
        activity.setTheme(R.style.Theme_NewTube);
        View page = activity.getLayoutInflater().inflate(R.layout.activity_mobile_browse, new FrameLayout(activity), false);
        BottomNavigationView tabs = page.findViewById(R.id.mobile_bottom_nav);
        tabs.getMenu().add(0, 1, 0, "Home").setIcon(R.drawable.ic_nav_you);
        assertFalse(tabs.findViewById(1).getBackground() instanceof RippleDrawable);
        assertNull(page.findViewById(R.id.mobile_search_button).getBackground());
        assertNull(page.findViewById(R.id.mobile_cast_button).getBackground());
    }
}
