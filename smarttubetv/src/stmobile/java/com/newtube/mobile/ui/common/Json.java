package com.newtube.mobile.ui.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONObject;

/** Reading YouTube's answers: whatever is missing on the way is null, empty or "". */
public final class Json {
    private Json() {
    }

    @Nullable
    public static JSONObject at(@Nullable JSONObject node, String... path) {
        for (String name : path) {
            node = node != null ? node.optJSONObject(name) : null;
        }
        return node;
    }

    @NonNull
    public static JSONArray array(@Nullable JSONObject node, String name) {
        JSONArray array = node != null ? node.optJSONArray(name) : null;
        return array != null ? array : new JSONArray();
    }

    /** The words of {"simpleText"} or {"runs"}. */
    @NonNull
    public static String text(@Nullable JSONObject parent, String name) {
        JSONObject text = at(parent, name);
        if (text == null) {
            return "";
        }
        if (text.has("simpleText")) {
            return text.optString("simpleText");
        }
        StringBuilder joined = new StringBuilder();
        JSONArray runs = array(text, "runs");
        for (int i = 0; i < runs.length(); i++) {
            JSONObject run = runs.optJSONObject(i);
            joined.append(run != null ? run.optString("text") : "");
        }
        return joined.toString();
    }

    /** The largest size of a picture: {@code sizes} is "thumbnails" or "sources". */
    @Nullable
    public static String lastUrl(@Nullable JSONObject image, String sizes) {
        JSONArray urls = array(image, sizes);
        JSONObject last = urls.optJSONObject(urls.length() - 1);
        String url = last != null ? last.optString("url", null) : null;
        return url != null && url.startsWith("//") ? "https:" + url : url;
    }
}
