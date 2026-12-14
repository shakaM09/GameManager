package com.example.myapplication;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class RawgGameResponse {
    private String name;

    @SerializedName("description_raw")
    private String descriptionRaw;

    @SerializedName("background_image")
    private String backgroundImage;

    private List<PlatformEntry> platforms;

    public String getName() {
        return name;
    }

    public String getDescription() {
        return descriptionRaw;
    }

    public String getImageUrl() {
        return backgroundImage;
    }

    public String getPlatformsText() {
        if (platforms == null || platforms.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (PlatformEntry entry : platforms) {
            if (entry == null || entry.platform == null || entry.platform.name == null) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append(", ");
            }
            builder.append(entry.platform.name);
        }
        return builder.toString();
    }

    private static class PlatformEntry {
        private Platform platform;
    }

    private static class Platform {
        private String name;
    }
}
