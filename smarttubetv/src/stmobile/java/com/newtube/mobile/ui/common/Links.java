package com.newtube.mobile.ui.common;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.TextUtils;

import com.liskovsoft.smartyoutubetv2.tv.R;

/** Opens a link from a YouTube text (a comment, a channel post). */
public final class Links {
    private Links() {
    }

    public static void share(Context context, String url) {
        Intent intent = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url);
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.mobile_watch_share)));
    }

    /** {@code context}: an activity. */
    public static void open(Context context, String url) {
        Uri uri = Uri.parse(url);
        // YouTube wraps outside links in its redirect page: go straight to the address itself.
        String host = uri.getHost();
        if (host != null && host.endsWith("youtube.com") && "/redirect".equals(uri.getPath())) {
            String target = uri.getQueryParameter("q");
            if (!TextUtils.isEmpty(target)) {
                uri = Uri.parse(target);
                host = uri.getHost();
            }
        }
        Intent intent = new Intent(Intent.ACTION_VIEW, uri);
        if (host != null && (host.endsWith("youtube.com") || host.equals("youtu.be"))) {
            // A YouTube address is ours to open (the manifest takes these links).
            intent.setPackage(context.getPackageName());
        }
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            intent.setPackage(null);
            try {
                context.startActivity(intent);
            } catch (ActivityNotFoundException ignored) {
                // Nothing on the device opens it.
            }
        }
    }
}
