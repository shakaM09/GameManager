package com.example.myapplication;

public class RatingSummary {
    private final double average;
    private final int count;
    private final int myRating;

    public RatingSummary(double average, int count, int myRating) {
        this.average = average;
        this.count = count;
        this.myRating = myRating;
    }

    public double getAverage() {
        return average;
    }

    public int getCount() {
        return count;
    }

    public int getMyRating() {
        return myRating;
    }
}
