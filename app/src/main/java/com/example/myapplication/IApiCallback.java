package com.example.myapplication;

public interface IApiCallback<T> {
    void onSuccess(T result);

    void onFailure(String message);
}
