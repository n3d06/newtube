package com.newtube.mobile.ui.settings;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.ConscryptMode;

/** Vietnamese typed without its marks finds the same settings. */
@RunWith(RobolectricTestRunner.class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = 34, application = android.app.Application.class)
public class SettingsSearchFoldTest {
    @Test
    public void marksAndTheStrokedDAreFolded() {
        assertEquals(SettingsSearch.normalize("do sang").trim(), SettingsSearch.normalize("Độ sáng").trim());
        assertEquals("tu dong an thanh duoi", SettingsSearch.normalize("Tự động ẩn thanh dưới").trim());
    }
}
