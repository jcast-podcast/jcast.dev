package dev.jcast.site;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import io.quarkiverse.roq.data.runtime.annotations.DataMapping;

/** Site-wide settings from {@code data/settings.yml}. */
@DataMapping("settings")
@JsonIgnoreProperties(ignoreUnknown = true)
public record Settings(String description, String author, String keywords, String ogImage, String instagram,
        String email, List<Platform> platforms) {

    /** A listening platform where the podcast can be followed. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Platform(String key, String label, String icon, String url) {
    }

    public Platform platform(String key) {
        return platforms.stream().filter(p -> p.key().equals(key)).findFirst().orElse(null);
    }
}
