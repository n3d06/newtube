package com.newtube.mobile.ui.browse;

import android.app.Activity;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;

import androidx.core.widget.TextViewCompat;

import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * NEWTUBE(you-subscreen): Browse's top bar. On a bottom-nav tab it is the app-name wordmark; a
 * section opened from a You row (Sports, Playlists, ...) is a sub-screen of You, so it gets a back
 * arrow and the section's name - like YouTube's You sub-pages - instead of a wordmark that gave
 * no hint where the user was or that back returns to You.
 */
final class BrowseTopBar {
    private static final float WORDMARK_SP = 22f;
    private static final float SUBSCREEN_TITLE_SP = 20f;
    private static final int SUBSCREEN_MIN_TITLE_SP = 14;

    private final TextView mTitle;
    private final View mBack;
    private final int mWordmarkInset;
    private final int mBesideBackInset;
    /** A logo from smarttubetv/local-res (git-ignored, debug builds of one PC); 0 elsewhere. */
    private final int mLocalWordmark;

    BrowseTopBar(Activity activity, Runnable onBack) {
        mTitle = activity.findViewById(R.id.mobile_title_bar);
        mBack = activity.findViewById(R.id.mobile_title_back);
        mBack.setOnClickListener(v -> onBack.run());
        mWordmarkInset = mTitle.getPaddingStart();
        mBesideBackInset = activity.getResources()
                .getDimensionPixelSize(R.dimen.mobile_dialog_title_inset_with_back);
        mLocalWordmark = activity.getResources().getIdentifier("local_wordmark", "drawable",
                activity.getResources().getResourcePackageName(R.id.mobile_title_bar));
        show(false, null);
    }

    /**
     * A tab shows the wordmark; a sub-screen shows the back arrow and {@code title} (the wordmark
     * text if the section came without one - the arrow is what matters).
     */
    void show(boolean subScreen, CharSequence title) {
        mBack.setVisibility(subScreen ? View.VISIBLE : View.GONE);
        String appName = mTitle.getContext().getString(R.string.app_name);
        boolean logo = !subScreen && mLocalWordmark != 0;
        mTitle.setText(logo ? "" : subScreen && title != null && title.length() > 0 ? title : appName);
        mTitle.setContentDescription(logo ? appName : null);
        mTitle.setCompoundDrawablesRelativeWithIntrinsicBounds(logo ? mLocalWordmark : 0, 0, 0, 0);
        // A long name ("All subscriptions" in Vietnamese, large system font) shrinks before it is cut.
        TextViewCompat.setAutoSizeTextTypeWithDefaults(mTitle, TextViewCompat.AUTO_SIZE_TEXT_TYPE_NONE);
        mTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, subScreen ? SUBSCREEN_TITLE_SP : WORDMARK_SP);
        if (subScreen) {
            TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(mTitle, SUBSCREEN_MIN_TITLE_SP,
                    (int) SUBSCREEN_TITLE_SP, 1, TypedValue.COMPLEX_UNIT_SP);
        }
        mTitle.setPaddingRelative(subScreen ? mBesideBackInset : mWordmarkInset,
                mTitle.getPaddingTop(), mTitle.getPaddingEnd(), mTitle.getPaddingBottom());
    }
}
