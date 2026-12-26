package com.newtube.mobile.ui.playback;

import android.app.Activity;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.URLSpan;
import android.text.util.Linkify;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.List;

import io.reactivex.rxjava3.disposables.Disposable;

/**
 * The video's description, opened from the watch page's views/date row. It replaced a block that
 * unfolded in the page and pushed the actions and Up next down. Built here and shown by the player
 * (showPlayerSheet), like {@link ChaptersSheet}.
 */
public final class DescriptionSheet {

    public interface Listener {
        void onTimestampClicked(long positionMs);

        void onHashtagClicked(String hashtag);
    }

    private DescriptionSheet() {
    }

    /**
     * {@code heightPx}: the room under the video, which the sheet fills, leaving the video undimmed;
     * 0 = a usual sheet. {@code durationMs} tells the video's timestamps from clock times.
     * {@code factsVideoId}: whose likes, views and date to show in boxes, null = none; {@code stats}
     * is the line of views and age that stands in when there are no boxes.
     */
    public static BottomSheetDialog create(@NonNull Activity activity, CharSequence title, CharSequence meta,
                                    CharSequence stats, @Nullable String factsVideoId,
                                    @NonNull CharSequence description, int heightPx, long durationMs,
                                    @NonNull Listener listener) {
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        View content = LayoutInflater.from(activity).inflate(R.layout.sheet_mobile_description, null);
        dialog.setContentView(content);

        if (heightPx > 0) {
            dialog.getBehavior().setMaxHeight(heightPx);
            // Fills the room even with a short text: with no dim, the page would show above it.
            content.setMinimumHeight(heightPx);
            Window window = dialog.getWindow();
            if (window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            }
        }

        setTextOrHide(content.findViewById(R.id.description_sheet_title), title);
        content.findViewById(R.id.description_sheet_close).setOnClickListener(v -> dialog.cancel());
        TextView metaView = content.findViewById(R.id.description_sheet_meta);
        if (factsVideoId != null) {
            setTextOrHide(metaView, meta);
            loadFacts(content, factsVideoId, () -> setTextOrHide(metaView, lines(meta, stats)));
        } else {
            setTextOrHide(metaView, lines(meta, stats));
        }
        bindHashtags(content, dialog, DescriptionFacts.hashtags(description), listener);
        TextView text = content.findViewById(R.id.description_sheet_text);
        setTextOrHide(text, withLinks(description, durationMs, listener));
        text.setMovementMethod(LinkMovementMethod.getInstance());

        return dialog;
    }

    private static CharSequence lines(CharSequence first, CharSequence second) {
        return TextUtils.isEmpty(first) ? second : TextUtils.isEmpty(second) ? first
                : TextUtils.concat(first, "\n", second);
    }

    /** Holds the place of the boxes (empty ones) until they are here; {@code onNone}: there are none. */
    private static void loadFacts(View content, String videoId, Runnable onNone) {
        ViewGroup row = content.findViewById(R.id.description_sheet_facts);
        for (int i = 0; i < DescriptionFacts.MAX; i++) {
            LayoutInflater.from(row.getContext()).inflate(R.layout.item_mobile_description_fact, row);
        }
        row.setVisibility(View.VISIBLE);
        Disposable load = DescriptionFacts.load(videoId).subscribe(facts -> bindFacts(row, facts), error -> {
            row.setVisibility(View.GONE);
            onNone.run();
        });
        content.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(@NonNull View v) {
            }

            @Override
            public void onViewDetachedFromWindow(@NonNull View v) {
                load.dispose();
            }
        });
    }

    private static void bindFacts(ViewGroup row, List<DescriptionFacts.Fact> facts) {
        for (int i = 0; i < row.getChildCount(); i++) {
            View box = row.getChildAt(i);
            box.setVisibility(i < facts.size() ? View.VISIBLE : View.GONE);
            if (i < facts.size()) {
                DescriptionFacts.Fact fact = facts.get(i);
                ((TextView) box.findViewById(R.id.description_fact_value)).setText(fact.value);
                ((TextView) box.findViewById(R.id.description_fact_label)).setText(fact.label);
                box.setContentDescription(!fact.spoken.isEmpty() ? fact.spoken : fact.value + " " + fact.label);
            }
        }
    }

    private static void bindHashtags(View content, BottomSheetDialog dialog, List<String> hashtags, Listener listener) {
        ViewGroup row = content.findViewById(R.id.description_sheet_hashtags);
        for (String hashtag : hashtags) {
            TextView chip = (TextView) LayoutInflater.from(row.getContext())
                    .inflate(R.layout.item_mobile_filter_chip, row, false);
            chip.setText(hashtag);
            chip.setOnClickListener(v -> {
                dialog.dismiss();
                listener.onHashtagClicked(hashtag);
            });
            row.addView(chip);
        }
        content.findViewById(R.id.description_sheet_hashtags_scroll)
                .setVisibility(hashtags.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private static CharSequence withLinks(CharSequence description, long durationMs, Listener listener) {
        SpannableString text = new SpannableString(description);
        Linkify.addLinks(text, Linkify.WEB_URLS);
        for (DescriptionTimestamps.Stamp stamp : DescriptionTimestamps.find(description, durationMs)) {
            if (text.getSpans(stamp.start, stamp.end, URLSpan.class).length == 0) {
                text.setSpan(new TimestampSpan(stamp.positionMs, listener), stamp.start, stamp.end,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        return text;
    }

    private static final class TimestampSpan extends ClickableSpan {
        private final long mPositionMs;
        private final Listener mListener;

        TimestampSpan(long positionMs, Listener listener) {
            mPositionMs = positionMs;
            mListener = listener;
        }

        @Override
        public void onClick(@NonNull View widget) {
            mListener.onTimestampClicked(mPositionMs);
        }

        @Override
        public void updateDrawState(@NonNull TextPaint paint) {
            paint.setColor(paint.linkColor); // like the comments: link blue, no underline
        }
    }

    private static void setTextOrHide(TextView view, CharSequence text) {
        view.setText(text);
        view.setVisibility(TextUtils.isEmpty(text) ? View.GONE : View.VISIBLE);
    }
}
