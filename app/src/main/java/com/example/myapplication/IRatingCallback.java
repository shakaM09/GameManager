package com.example.myapplication;

public interface IRatingCallback {
    default void onRatingsReceived(RatingSummary summary) {
    }

    default void onOperationComplete(boolean success, String message) {
    }
}
