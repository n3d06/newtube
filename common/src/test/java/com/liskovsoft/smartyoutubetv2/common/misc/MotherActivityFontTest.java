package com.liskovsoft.smartyoutubetv2.common.misc;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class MotherActivityFontTest {
    @Test
    public void onlyEnlargedTextIsTrimmed() {
        assertEquals(1.36f, MotherActivity.trimFontScale(1.45f), 0.001f);
        assertEquals(1f, MotherActivity.trimFontScale(1f), 0f);
        assertEquals(0.85f, MotherActivity.trimFontScale(0.85f), 0f);
    }
}
