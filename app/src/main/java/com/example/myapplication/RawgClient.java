package com.example.myapplication;

import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class RawgClient {
    private static final String TAG = "RawgDebug";
    private static final String BASE_URL = "https://api.rawg.io/api/games";

    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build();
    private final Gson gson = new Gson();

    public void searchGame(String name, IApiCallback<RawgSearchResponse> callback) {
        HttpUrl url = HttpUrl.get(BASE_URL).newBuilder()
                .addQueryParameter("key", BuildConfig.RAWG_API_KEY)
                .addQueryParameter("search", name)
                .addQueryParameter("page_size", "1")
                .build();
        execute(url, RawgSearchResponse.class, callback);
    }

    public void getGame(int id, IApiCallback<RawgGameResponse> callback) {
        HttpUrl url = HttpUrl.get(BASE_URL + "/" + id).newBuilder()
                .addQueryParameter("key", BuildConfig.RAWG_API_KEY)
                .build();
        execute(url, RawgGameResponse.class, callback);
    }

    public void getTrailers(int id, IApiCallback<RawgMoviesResponse> callback) {
        HttpUrl url = HttpUrl.get(BASE_URL + "/" + id + "/movies").newBuilder()
                .addQueryParameter("key", BuildConfig.RAWG_API_KEY)
                .build();
        execute(url, RawgMoviesResponse.class, callback);
    }

    private <T> void execute(HttpUrl url, Class<T> type, IApiCallback<T> callback) {
        if (BuildConfig.RAWG_API_KEY.isEmpty()) {
            callback.onFailure("Missing RAWG_API_KEY in local.properties");
            return;
        }
        Request request = new Request.Builder().url(url).build();
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "Network request failed", e);
                callback.onFailure("Network error, check your connection");
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                try (Response res = response) {
                    if (res.isSuccessful() && res.body() != null) {
                        String jsonResponse = res.body().string();
                        Log.d(TAG, "JSON Response: " + jsonResponse);
                        try {
                            T result = gson.fromJson(jsonResponse, type);
                            if (result == null) {
                                callback.onFailure("Empty response from the server");
                            } else {
                                callback.onSuccess(result);
                            }
                        } catch (JsonParseException e) {
                            Log.e(TAG, "Bad JSON", e);
                            callback.onFailure("Unexpected response from the server");
                        }
                    } else {
                        int statusCode = res.code();
                        Log.e(TAG, "Server error: " + statusCode);
                        if (statusCode == 401 || statusCode == 403) {
                            callback.onFailure("RAWG API key is wrong (" + statusCode + ")");
                        } else {
                            callback.onFailure("Server error: " + statusCode);
                        }
                    }
                }
            }
        });
    }
}
