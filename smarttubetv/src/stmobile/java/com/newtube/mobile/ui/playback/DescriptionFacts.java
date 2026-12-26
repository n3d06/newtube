package com.newtube.mobile.ui.playback;

import androidx.annotation.VisibleForTesting;

import com.liskovsoft.sharedutils.rx.RxHelper;
import com.newtube.mobile.ui.common.Json;
import com.newtube.mobile.ui.common.WebApi;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.reactivex.rxjava3.core.Observable;

/**
 * The boxes of the description: likes, the exact views and the date. The website has them ready,
 * worded in the app's language; the player's own metadata only has "58K views" and "23 hours ago".
 */
final class DescriptionFacts {
    static final int MAX = 3;
    private static final int MAX_HASHTAGS = 15;
    private static final String FIELDS = "engagementPanels.engagementPanelSectionListRenderer.content."
            + "structuredDescriptionContentRenderer.items.videoDescriptionHeaderRenderer.factoid";
    // Not a part of a link ("page#top") nor just a number ("#71").
    private static final Pattern HASHTAG =
            Pattern.compile("(?<![\\p{L}\\p{M}\\p{N}_&/#])#(?=[\\p{N}_]*\\p{L})[\\p{L}\\p{M}\\p{N}_]+");

    static final class Fact {
        final String value;
        final String label;
        final String spoken;

        Fact(String value, String label, String spoken) {
            this.value = value;
            this.label = label;
            this.spoken = spoken;
        }
    }

    private DescriptionFacts() {
    }

    /** An error when there are none: a live or private video, no network. */
    static Observable<List<Fact>> load(String videoId) {
        return RxHelper.fromCallable(() -> {
            List<Fact> facts = parse(WebApi.post("next", "videoId", videoId, FIELDS));
            if (facts.isEmpty()) {
                throw new IOException("no facts");
            }
            return facts;
        });
    }

    @VisibleForTesting
    static List<Fact> parse(String json) throws JSONException {
        JSONArray panels = Json.array(new JSONObject(json), "engagementPanels");
        for (int i = 0; i < panels.length(); i++) {
            JSONArray items = Json.array(Json.at(panels.optJSONObject(i), "engagementPanelSectionListRenderer",
                    "content", "structuredDescriptionContentRenderer"), "items");
            for (int j = 0; j < items.length(); j++) {
                JSONArray boxes = Json.array(Json.at(items.optJSONObject(j), "videoDescriptionHeaderRenderer"), "factoid");
                if (boxes.length() > 0) {
                    return facts(boxes);
                }
            }
        }
        return Collections.emptyList();
    }

    private static List<Fact> facts(JSONArray boxes) {
        List<Fact> facts = new ArrayList<>();
        for (int i = 0; i < boxes.length() && facts.size() < MAX; i++) {
            JSONObject box = boxes.optJSONObject(i);
            JSONObject fact = Json.at(box, "factoidRenderer");
            if (fact == null) {
                fact = Json.at(box, "viewCountFactoidRenderer", "factoid", "factoidRenderer");
            }
            String value = Json.text(fact, "value");
            // Hidden likes have a word there, if anything.
            if (value.matches("(?s).*\\p{Nd}.*")) {
                facts.add(new Fact(value, Json.text(fact, "label"), fact.optString("accessibilityText")));
            }
        }
        return facts;
    }

    /** The different hashtags of a description, in its order. */
    static List<String> hashtags(CharSequence description) {
        Map<String, String> tags = new LinkedHashMap<>();
        Matcher matcher = HASHTAG.matcher(description);
        while (matcher.find() && tags.size() < MAX_HASHTAGS) {
            String key = matcher.group().toLowerCase(Locale.ROOT);
            if (!tags.containsKey(key)) {
                tags.put(key, matcher.group());
            }
        }
        return new ArrayList<>(tags.values());
    }
}
