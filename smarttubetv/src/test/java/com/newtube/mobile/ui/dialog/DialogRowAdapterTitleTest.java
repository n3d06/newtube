package com.newtube.mobile.ui.dialog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** NEWTUBE(sheet-title): a section header that only repeats the sheet's title is left out. */
public class DialogRowAdapterTitleTest {

    @Test
    public void theSameWordsAreARepeat() {
        assertTrue(DialogRowAdapter.repeatsTitle("Playback queue", "Playback queue"));
        assertTrue(DialogRowAdapter.repeatsTitle(" video speed ", "Video speed"));
    }

    @Test
    public void aDifferentHeaderStays() {
        assertFalse(DialogRowAdapter.repeatsTitle("Quality", "Video speed"));
        assertFalse(DialogRowAdapter.repeatsTitle("Playback queue", "Playback"));
    }

    @Test
    public void anUntitledSheetKeepsItsHeaders() {
        assertFalse(DialogRowAdapter.repeatsTitle("Repeat mode", null));
    }

    @Test
    public void theOnlyHeaderNamesAnUntitledSheet() {
        assertEquals("Repeat mode", DialogRowAdapter.sheetTitle(
                Collections.singletonList(radio("Repeat mode")), null));
    }

    @Test
    public void severalSectionsLeaveTheSheetUntitled() {
        assertNull(DialogRowAdapter.sheetTitle(Arrays.asList(radio("Zoom"), radio("Aspect ratio")), null));
    }

    @Test
    public void aSheetKeepsItsOwnTitle() {
        assertEquals("Playback", DialogRowAdapter.sheetTitle(
                Collections.singletonList(radio("Repeat mode")), "Playback"));
    }

    @Test
    public void onlyRowsWithAnActionMakeAVideoMenu() {
        UiOptionItem action = (UiOptionItem) UiOptionItem.from("Share");
        OptionCategory plain = OptionCategory.singleButton(UiOptionItem.from("One"));
        assertFalse(DialogRowAdapter.isVideoMenu(Collections.singletonList(plain)));
        action.setMenuItem(MainUIData.MENU_ITEM_SHARE_LINK);
        assertTrue(DialogRowAdapter.isVideoMenu(Arrays.asList(plain, OptionCategory.singleButton(action))));
    }

    private static OptionCategory radio(String title) {
        List<OptionItem> items = Collections.singletonList(UiOptionItem.from("One"));
        return OptionCategory.radioList(title, items);
    }
}
