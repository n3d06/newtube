package com.newtube.mobile.ui.dialog;

import androidx.annotation.DrawableRes;

import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.HashMap;
import java.util.Map;

/** NEWTUBE(menu-icons): the icon of each action in the menu of a video, by its MainUIData.MENU_ITEM_* id. */
final class VideoMenuIcons {
    private static final Map<Long, Integer> ICONS = new HashMap<>();

    static {
        ICONS.put(MainUIData.MENU_ITEM_PLAY_NEXT, R.drawable.ic_menu_play_next);
        ICONS.put(MainUIData.MENU_ITEM_ADD_TO_QUEUE, R.drawable.ic_menu_play_last);
        ICONS.put(MainUIData.MENU_ITEM_ADD_TO_WATCH_LATER, R.drawable.ic_nav_history_outline);
        ICONS.put(MainUIData.MENU_ITEM_ADD_TO_PLAYLIST, R.drawable.ic_menu_playlist);
        ICONS.put(MainUIData.MENU_ITEM_RECENT_PLAYLIST, R.drawable.ic_menu_playlist);
        ICONS.put(MainUIData.MENU_ITEM_SAVE_REMOVE_PLAYLIST, R.drawable.ic_menu_playlist);
        ICONS.put(MainUIData.MENU_ITEM_DOWNLOAD, R.drawable.ic_menu_download);
        ICONS.put(MainUIData.MENU_ITEM_SHARE_LINK, R.drawable.ic_menu_share);
        ICONS.put(MainUIData.MENU_ITEM_SHARE_EMBED_LINK, R.drawable.ic_menu_embed);
        ICONS.put(MainUIData.MENU_ITEM_NOT_INTERESTED, R.drawable.ic_menu_not_interested);
        ICONS.put(MainUIData.MENU_ITEM_NOT_RECOMMEND_CHANNEL, R.drawable.ic_menu_not_recommend);
        ICONS.put(MainUIData.MENU_ITEM_BLOCK_CHANNEL, R.drawable.ic_menu_block_channel);
        ICONS.put(MainUIData.MENU_ITEM_CREATE_PLAYLIST, R.drawable.ic_player_playlist_add);
        ICONS.put(MainUIData.MENU_ITEM_ADD_TO_NEW_PLAYLIST, R.drawable.ic_player_playlist_add);
        ICONS.put(MainUIData.MENU_ITEM_RENAME_PLAYLIST, R.drawable.ic_menu_rename);
        ICONS.put(MainUIData.MENU_ITEM_PLAYLIST_ORDER, R.drawable.ic_menu_sort);
        ICONS.put(MainUIData.MENU_ITEM_OPEN_PLAYLIST, R.drawable.ic_player_queue);
        ICONS.put(MainUIData.MENU_ITEM_SHOW_QUEUE, R.drawable.ic_player_queue);
        ICONS.put(MainUIData.MENU_ITEM_OPEN_CHANNEL, R.drawable.ic_nav_you_outline);
        ICONS.put(MainUIData.MENU_ITEM_SUBSCRIBE, R.drawable.ic_nav_subscriptions_outline);
        ICONS.put(MainUIData.MENU_ITEM_STREAM_REMINDER, R.drawable.ic_channel_bell);
        ICONS.put(MainUIData.MENU_ITEM_PLAY_VIDEO, R.drawable.ic_menu_play);
        ICONS.put(MainUIData.MENU_ITEM_PLAY_VIDEO_INCOGNITO, R.drawable.ic_settings_privacy);
        ICONS.put(MainUIData.MENU_ITEM_PLAY_FROM_START, R.drawable.ic_player_replay);
        ICONS.put(MainUIData.MENU_ITEM_MARK_AS_WATCHED, R.drawable.ic_mobile_check);
        ICONS.put(MainUIData.MENU_ITEM_REMOVE_FROM_HISTORY, R.drawable.ic_comment_delete);
        ICONS.put(MainUIData.MENU_ITEM_REMOVE_FROM_SUBSCRIPTIONS, R.drawable.ic_comment_delete);
        ICONS.put(MainUIData.MENU_ITEM_CLEAR_HISTORY, R.drawable.ic_comment_delete);
        ICONS.put(MainUIData.MENU_ITEM_PIN_TO_SIDEBAR, R.drawable.ic_comment_pin);
        ICONS.put(MainUIData.MENU_ITEM_OPEN_DESCRIPTION, R.drawable.ic_settings_about);
    }

    private VideoMenuIcons() {
    }

    /** 0 for an action without an icon: its row keeps the space, so the texts stay in line. */
    @DrawableRes
    static int of(long menuItem) {
        Integer icon = ICONS.get(menuItem);
        return icon != null ? icon : 0;
    }
}
