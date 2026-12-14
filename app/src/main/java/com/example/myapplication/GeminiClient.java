package com.example.myapplication;

import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class GeminiClient {
    private static final String TAG = "GeminiDebug";
    private static final String MODEL_NAME = "gemini-3.5-flash-lite";
    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/";

    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build();
    private final Gson gson = new Gson();

    public void ask(String question, IApiCallback<String> callback) {
        if (BuildConfig.GEMINI_API_KEY.isEmpty()) {
            callback.onFailure("Missing GEMINI_API_KEY in local.properties");
            return;
        }
        String json = gson.toJson(new GeminiRequest(question));
        MediaType jsonType = MediaType.get("application/json; charset=utf-8");
        RequestBody body = RequestBody.create(json, jsonType);
        Request request = new Request.Builder()
                .url(BASE_URL + MODEL_NAME + ":generateContent")
                .addHeader("x-goog-api-key", BuildConfig.GEMINI_API_KEY)
                .post(body)
                .build();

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
                            GeminiResponse geminiResponse = gson.fromJson(jsonResponse, GeminiResponse.class);
                            callback.onSuccess(geminiResponse != null ? geminiResponse.getAnswer() : "No answer received");
                        } catch (JsonParseException e) {
                            Log.e(TAG, "Bad JSON", e);
                            callback.onFailure("Unexpected response from Gemini");
                        }
                    } else {
                        int statusCode = res.code();
                        String errorBody = res.body() != null ? res.body().string() : "";
                        Log.e(TAG, "Server error: " + statusCode);
                        Log.e(TAG, "Error body: " + errorBody);
                        callback.onFailure(describeError(statusCode));
                    }
                }
            }
        });
    }

    private String describeError(int statusCode) {
        switch (statusCode) {
            case 400:
                return "Gemini rejected the request (400)";
            case 401:
            case 403:
                return "Gemini API key is missing or wrong (" + statusCode + ")";
            case 404:
                return "Gemini model is not available (404), check MODEL_NAME";
            case 429:
                return "Gemini quota exceeded (429), try again later";
            case 503:
                return "Gemini is overloaded (503), try again later";
            default:
                return "Gemini server error: " + statusCode;
        }
    }
}
