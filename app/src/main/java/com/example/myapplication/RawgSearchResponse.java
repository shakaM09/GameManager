package com.example.myapplication;

import java.util.List;

public class RawgSearchResponse {
    private List<Result> results;

    public int getFirstId() {
        if (results == null || results.isEmpty()) {
            return -1;
        }
        return results.get(0).id;
    }

    private static class Result {
        private int id;
        private String name;
    }
}
