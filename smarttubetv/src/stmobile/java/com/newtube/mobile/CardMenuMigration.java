package com.newtube.mobile;

import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;

import java.util.ArrayList;
import java.util.List;

/**
 * NEWTUBE(menu): one-shot reshaping of the card menu for the phone - Share on, right after
 * Download (YouTube's place for it), and "Block the channel" below "Play next" so the everyday
 * actions lead. Applied only to a menu that is still exactly as shipped
 * ({@link MainUIData#isMenuConfigDefault()}): a user who enabled, disabled or moved anything keeps
 * their menu untouched.
 */
public final class CardMenuMigration {
    private CardMenuMigration() {
    }

    /** The actions YouTube's own menu has, in its order; a recent playlist sits with the playlists. */
    private static final long[] YOUTUBE_ORDER = {MainUIData.MENU_ITEM_PLAY_NEXT, MainUIData.MENU_ITEM_ADD_TO_QUEUE,
            MainUIData.MENU_ITEM_ADD_TO_WATCH_LATER, MainUIData.MENU_ITEM_ADD_TO_PLAYLIST, MainUIData.MENU_ITEM_RECENT_PLAYLIST,
            MainUIData.MENU_ITEM_DOWNLOAD, MainUIData.MENU_ITEM_SHARE_LINK, MainUIData.MENU_ITEM_NOT_INTERESTED,
            MainUIData.MENU_ITEM_NOT_RECOMMEND_CHANNEL};

    /** The phone's menu order: YouTube's, then our extras in the stock order (the Settings' "Usual order"). */
    public static List<Long> phoneOrder(List<Long> stockOrder) {
        List<Long> result = new ArrayList<>();
        for (long item : YOUTUBE_ORDER) {
            if (stockOrder.contains(item)) {
                result.add(item);
            }
        }
        for (Long item : stockOrder) {
            if (!result.contains(item)) {
                result.add(item);
            }
        }
        return result;
    }

    /** Moves a menu nobody reordered to {@link #phoneOrder}; an order of the user's own stays. */
    static void useYouTubeOrder(MainUIData ui) {
        List<Long> stock = ui.getDefaultMenuItemsOrder();
        if (isShippedOrder(ui.getMenuItemsOrdered(), stock)) {
            ui.setMenuItemsOrder(phoneOrder(stock));
        }
    }

    /** Starts with the stock order or the phone's earlier one (Share and Block moved); providers follow. */
    static boolean isShippedOrder(List<Long> order, List<Long> stock) {
        if (order.size() < stock.size()) {
            return false;
        }
        List<Long> own = order.subList(0, stock.size());
        return own.equals(stock) || own.equals(blockAfterPlayNext(shareAfterDownload(stock)));
    }

    static void applyIfDefault(MainUIData ui) {
        if (!ui.isMenuConfigDefault()) {
            return;
        }
        ui.setMenuItemEnabled(MainUIData.MENU_ITEM_SHARE_LINK);

        // MainUIData.setMenuItemIndex removes the item and re-inserts it at the index, so each step
        // passes the item's index in the list AFTER that step.
        List<Long> step1 = shareAfterDownload(ui.getMenuItemsOrdered());
        ui.setMenuItemIndex(step1.indexOf(MainUIData.MENU_ITEM_SHARE_LINK), MainUIData.MENU_ITEM_SHARE_LINK);
        List<Long> step2 = blockAfterPlayNext(step1);
        ui.setMenuItemIndex(step2.indexOf(MainUIData.MENU_ITEM_BLOCK_CHANNEL), MainUIData.MENU_ITEM_BLOCK_CHANNEL);
    }

    /** {@code order} with Share moved to right after Download (unchanged if Download is absent). */
    static List<Long> shareAfterDownload(List<Long> order) {
        return moveAfter(order, MainUIData.MENU_ITEM_SHARE_LINK, MainUIData.MENU_ITEM_DOWNLOAD, false);
    }

    /** {@code order} with Block moved to right after Play next - only ever DOWN the menu. */
    static List<Long> blockAfterPlayNext(List<Long> order) {
        return moveAfter(order, MainUIData.MENU_ITEM_BLOCK_CHANNEL, MainUIData.MENU_ITEM_PLAY_NEXT, true);
    }

    private static List<Long> moveAfter(List<Long> order, long item, long anchor, boolean onlyDown) {
        List<Long> result = new ArrayList<>(order);
        int itemIdx = result.indexOf(item);
        int anchorIdx = result.indexOf(anchor);
        if (anchorIdx < 0 || (onlyDown && (itemIdx < 0 || itemIdx > anchorIdx))) {
            return result;
        }
        result.remove(item);
        result.add(result.indexOf(anchor) + 1, item);
        return result;
    }
}
