package com.newtube.mobile.ui.common;

import android.view.ViewTreeObserver;

import androidx.recyclerview.widget.RecyclerView;

/**
 * NEWTUBE(motion): tells when a list's first rows (after {@code above} others) are laid out, so what covers it while it loads
 * fades out over them. Those rows skip the item animator's own fade-in: faded together, both were
 * half transparent at once and the screen dipped to the background for ~150 ms.
 */
final class FirstRows {
    /** A list that never lays out its rows (an error lands meanwhile) is still uncovered. */
    private static final long WAIT_MS = 400;

    private FirstRows() {
    }

    static void whenLaidOut(RecyclerView list, int above, Runnable action) {
        if (list.getChildCount() > above && !list.hasPendingAdapterUpdates()) {
            action.run();
            return;
        }
        RecyclerView.ItemAnimator animator = list.getItemAnimator();
        list.setItemAnimator(null); // decided at layout: the first rows appear whole
        boolean[] done = {false};
        Runnable once = () -> {
            if (done[0]) {
                return;
            }
            done[0] = true;
            if (list.getItemAnimator() == null) {
                list.setItemAnimator(animator);
            }
            action.run();
        };
        list.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                if (!done[0] && (list.getChildCount() <= above || list.hasPendingAdapterUpdates())) {
                    return true; // not yet
                }
                ViewTreeObserver observer = list.getViewTreeObserver();
                if (observer.isAlive()) {
                    observer.removeOnPreDrawListener(this);
                }
                list.post(once); // this frame draws the rows under the cover; the fade starts next
                return true;
            }
        });
        list.postDelayed(once, WAIT_MS);
    }
}
