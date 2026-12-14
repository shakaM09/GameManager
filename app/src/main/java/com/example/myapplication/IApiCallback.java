package com.example.myapplication;

/**
 * The single callback used by every asynchronous operation in the app (network and Firestore).
 * For operations that only report an outcome, T is a String holding the message to show.
 */
public interface IApiCallback<T> {
    void onSuccess(T result);

    void onFailure(String message);
}
