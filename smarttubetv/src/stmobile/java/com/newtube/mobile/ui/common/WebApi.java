package com.newtube.mobile.ui.common;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.liskovsoft.googlecommon.common.helpers.RetrofitOkHttpHelper;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.Locale;

import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okio.Buffer;

/** Questions to YouTube that the service has no call for. Not on the main thread. */
public final class WebApi {
    private static final String URL = "https://www.youtube.com/youtubei/v1/";

    private WebApi() {
    }

    /** The {@code field}s (a field mask) of a WEB answer, in the app's language, asked without the account. */
    public static String post(String endpoint, String key, String value, String field) throws IOException, JSONException {
        return post(endpoint, new JSONObject().put(key, value), field);
    }

    /** {@code body}: what to ask for; the client is added to it. */
    public static String post(String endpoint, JSONObject body, String field) throws IOException, JSONException {
        String language = language(Locale.getDefault());
        try {
            return post(endpoint, body, field, language);
        } catch (UnknownLanguageException e) {
            return post(endpoint, body, field, "en");
        }
    }

    /** As the signed-in account. {@code body}: complete, for the TV client, the only one its sign-in is good for. */
    public static String postSigned(String endpoint, String body, @Nullable String field) throws IOException {
        try (Response response = RetrofitOkHttpHelper.getClient().newCall(request(endpoint, body, field)).execute()) {
            return read(response);
        }
    }

    /** YouTube answers 400 to a language it does not have. */
    private static final class UnknownLanguageException extends IOException {
    }

    @VisibleForTesting
    static String language(Locale locale) {
        String language = locale.toLanguageTag().split("-")[0]; // not getLanguage(): "in", "iw"
        if (language.equals("zh")) {
            String country = locale.getCountry();
            return country.equals("TW") || country.equals("HK") ? "zh-" + country : "zh-CN";
        }
        return language;
    }

    private static String post(String endpoint, JSONObject body, String field, String language)
            throws IOException, JSONException {
        JSONObject client = new JSONObject().put("clientName", "WEB").put("clientVersion", "2.20260101.00.00")
                .put("hl", language);
        body.put("context", new JSONObject().put("client", client));
        Request request = request(endpoint, body.toString(), field);
        RetrofitOkHttpHelper.addAuthSkip(request);
        try (Response response = RetrofitOkHttpHelper.getClient().newCall(request).execute()) {
            if (response.code() == 400 && !language.equals("en")) {
                throw new UnknownLanguageException();
            }
            return read(response);
        }
    }

    private static Request request(String endpoint, String body, @Nullable String field) {
        Request.Builder request = new Request.Builder().url(URL + endpoint)
                .post(RequestBody.create(MediaType.parse("application/json"), body));
        if (field != null) {
            request.header("X-Goog-FieldMask", field);
        }
        return request.build();
    }

    private static String read(Response response) throws IOException {
        if (!response.isSuccessful() || response.body() == null) {
            throw new IOException("HTTP " + response.code());
        }
        return response.body().string();
    }

    /** Just enough protobuf for the parameters YouTube takes: fields in the order they are added. */
    public static final class Proto {
        private final Buffer mBytes = new Buffer();

        public Proto number(int field, int value) {
            varint(field << 3);
            varint(value);
            return this;
        }

        public Proto string(int field, String value) {
            return bytes(field, new Buffer().writeUtf8(value));
        }

        public Proto message(int field, Proto value) {
            return bytes(field, value.mBytes.clone());
        }

        private Proto bytes(int field, Buffer value) {
            varint(field << 3 | 2);
            varint((int) value.size());
            mBytes.write(value, value.size());
            return this;
        }

        private void varint(int value) {
            while ((value & ~0x7F) != 0) {
                mBytes.writeByte(value & 0x7F | 0x80);
                value >>>= 7;
            }
            mBytes.writeByte(value);
        }

        public String base64() {
            return mBytes.clone().readByteString().base64();
        }

        public String base64Url() {
            return mBytes.clone().readByteString().base64Url();
        }
    }

    public static String percentEncoded(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
