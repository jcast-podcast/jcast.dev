package dev.jcast.site;

import io.quarkus.test.junit.QuarkusTestProfile;

import java.util.Map;

/**
 * A second site with the real templates: the content and data of src/test/fixture-site/, which hold the cases the
 * released content has no example of (a special label, a draft, a guest without profile...).
 */
public class FixtureSiteProfile implements QuarkusTestProfile {

    @Override
    public Map<String, String> getConfigOverrides() {
        return Map.of(
                "site.content-dir", "src/test/fixture-site/content",
                "quarkus.roq.data.dir", "src/test/fixture-site/data");
    }
}
