package dev.jcast.site;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import io.quarkiverse.roq.data.runtime.annotations.DataMapping;

/** Hosts, guests and authors: one file per person in {@code data/people/}, keyed by file name. */
@DataMapping(value = "people", type = DataMapping.Type.OBJECT_DIR)
public record People(Map<String, Person> map) {

    public Person get(Object id) {
        return id == null ? null : map.get(String.valueOf(id));
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Person(
            String name,
            /* Stable identifier for structured data, the id on their own website, else https://jcast.dev/#person-x */
            String id,
            String url,
            List<String> sameAs,
            String bio,
            @JsonProperty("about_blurb") String aboutBlurb,
            String description,
            String image,
            String thumbnail,
            LinkedHashMap<String, String> socials) {

        /** Portrait: image, else thumbnail (UC-002 BR-004). */
        public String portrait() {
            return image != null && !image.isBlank() ? image : thumbnail;
        }

        /** Introduction on the about page: about text, else bio, else description (UC-005 A1). */
        public String intro() {
            return firstNonBlank(aboutBlurb, bio, description);
        }

        /** The website, or null when it is not filled in: a blank value is no link (UC-005 BR-002). */
        @Override
        public String url() {
            return url == null || url.isBlank() ? null : url;
        }

        /** The social profiles that are filled in, alphabetical as before (Hugo ranged over maps by key); UC-005 BR-002. */
        public Map<String, String> socialLinks() {
            Map<String, String> links = new java.util.TreeMap<>();
            if (socials != null) {
                socials.forEach((service, link) -> {
                    if (link != null && !link.isBlank()) {
                        links.put(service, link);
                    }
                });
            }
            return links;
        }

        private static String firstNonBlank(String... values) {
            for (String v : values) {
                if (v != null && !v.isBlank()) {
                    return v;
                }
            }
            return null;
        }
    }
}
