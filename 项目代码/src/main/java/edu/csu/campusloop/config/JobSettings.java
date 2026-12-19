package edu.csu.campusloop.config;

import java.util.Map;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("campus-loop.jobs")
public record JobSettings(boolean enabled, Integer batchSize, Map<Integer, ClubScope> departureScopes) {
    public JobSettings {
        departureScopes = departureScopes == null ? Map.of() : Map.copyOf(departureScopes);
    }

    public int limit() {
        return batchSize == null ? 100 : Math.clamp(batchSize, 1, 500);
    }

    public record ClubScope(String scopeSha256, Set<Integer> categoryIds) {
        public ClubScope {
            categoryIds = categoryIds == null ? Set.of() : Set.copyOf(categoryIds);
        }
    }
}
