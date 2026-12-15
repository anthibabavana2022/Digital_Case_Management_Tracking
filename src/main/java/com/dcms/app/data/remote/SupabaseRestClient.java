package com.dcms.app.data.remote;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.dcms.app.BuildConfig;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public final class SupabaseRestClient {
    public interface ResultCallback {
        void onSuccess(@NonNull Response response, @Nullable String body);

        void onFailure(@NonNull IOException error);
    }

    private static final MediaType JSON =
            MediaType.parse("application/json");

    private final OkHttpClient client =
            new OkHttpClient();

    public void get(
            @NonNull String table,
            @Nullable String query,
            @NonNull ResultCallback callback) {
        execute(
                newRequest(table, query)
                        .get()
                        .build(),
                callback);
    }

    public void insert(
            @NonNull String table,
            @NonNull String json,
            @NonNull ResultCallback callback) {
        execute(
                newRequest(table, null)
                        .post(RequestBody.create(json, JSON))
                        .header("Prefer", "return=representation")
                        .build(),
                callback);
    }

    public void update(
            @NonNull String table,
            @NonNull String query,
            @NonNull String json,
            @NonNull ResultCallback callback) {
        execute(
                newRequest(table, query)
                        .patch(RequestBody.create(json, JSON))
                        .header("Prefer", "return=representation")
                        .build(),
                callback);
    }

    public void delete(
            @NonNull String table,
            @NonNull String query,
            @NonNull ResultCallback callback) {
        execute(
                newRequest(table, query)
                        .delete()
                        .build(),
                callback);
    }

    private Request.Builder newRequest(
            @NonNull String table,
            @Nullable String query) {
        String baseUrl = normalizedBaseUrl();
        String url = baseUrl + table;
        if (query != null && !query.isEmpty()) {
            url += "?" + query;
        }
        return new Request.Builder()
                .url(url)
                .header("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                .header(
                        "Authorization",
                        "Bearer " + BuildConfig.SUPABASE_PUBLISHABLE_KEY);
    }

    private String normalizedBaseUrl() {
        String url = BuildConfig.SUPABASE_URL;
        return url.endsWith("/") ? url : url + "/";
    }

    private void execute(
            @NonNull Request request,
            @NonNull ResultCallback callback) {
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onResponse(
                    @NonNull Call call,
                    @NonNull Response response) {
                try (Response closedResponse = response) {
                    String body = closedResponse.body() == null
                            ? null
                            : closedResponse.body().string();
                    if (closedResponse.isSuccessful()) {
                        callback.onSuccess(closedResponse, body);
                    } else {
                        callback.onFailure(new IOException(
                                "Supabase REST error "
                                        + closedResponse.code()
                                        + ": "
                                        + body));
                    }
                } catch (IOException error) {
                    callback.onFailure(error);
                }
            }

            @Override
            public void onFailure(
                    @NonNull Call call,
                    @NonNull IOException error) {
                callback.onFailure(error);
            }
        });
    }
}
