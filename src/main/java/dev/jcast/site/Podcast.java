package dev.jcast.site;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import io.quarkiverse.roq.data.runtime.annotations.DataMapping;

/** Podcast metadata, seasons and their hosts from {@code data/podcast.yml}. */
@DataMapping("podcast")
@JsonIgnoreProperties(ignoreUnknown = true)
public record Podcast(String name, String description, String url, String inLanguage, String image, String webFeed,
        List<String> sameAs, List<Season> seasons) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Season(Integer number, List<String> hosts, String image) {
    }

    public Season season(Object number) {
        if (number == null || seasons == null) {
            return null;
        }
        return seasons.stream().filter(s -> String.valueOf(s.number()).equals(String.valueOf(number))).findFirst()
                .orElse(null);
    }
}
