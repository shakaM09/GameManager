package com.example.myapplication;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class RawgMoviesResponse {
    private List<Movie> results;

    public String getFirstTrailerUrl() {
        if (results == null || results.isEmpty()) {
            return null;
        }
        Movie movie = results.get(0);
        if (movie == null || movie.data == null) {
            return null;
        }
        if (movie.data.low != null && !movie.data.low.isEmpty()) {
            return movie.data.low;
        }
        return movie.data.max;
    }

    private static class Movie {
        private String name;
        private Data data;
    }

    private static class Data {
        @SerializedName("480")
        private String low;
        private String max;
    }
}
