package com.example.myapplication;

public class GameInfo {
    private final String name;
    private final String description;
    private final String platforms;
    private final String imageUrl;
    private String trailerUrl;

    public GameInfo(String name, String description, String platforms, String imageUrl) {
        this.name = name;
        this.description = description;
        this.platforms = platforms;
        this.imageUrl = imageUrl;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getPlatforms() {
        return platforms;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public String getTrailerUrl() {
        return trailerUrl;
    }

    public void setTrailerUrl(String trailerUrl) {
        this.trailerUrl = trailerUrl;
    }
}
