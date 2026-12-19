package edu.csu.campusloop.common;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import edu.csu.campusloop.config.JobSettings;
import edu.csu.campusloop.entity.Category;
import edu.csu.campusloop.entity.Club;
import edu.csu.campusloop.mapper.CategoryMapper;
import edu.csu.campusloop.service.impl.ClubScopePolicy;
import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

class DevelopmentJobsTest {
    private JobSettings settings(String override) throws IOException {
        var env = new StandardEnvironment();
        var sources = env.getPropertySources();
        sources.remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        sources.remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
        if (override != null) sources.addFirst(new MapPropertySource("override",
                Map.of("CAMPUS_LOOP_JOBS_ENABLED", override)));
        sources.addLast(new YamlPropertySourceLoader().load("dev",
                new ClassPathResource("application-dev.yml")).getFirst());
        return Binder.get(env).bind("campus-loop.jobs", JobSettings.class).get();
    }

    @Test
    void devDispatchDefaultsOnAndCanBeDisabled() throws IOException {
        assertTrue(settings(null).enabled());
        assertFalse(settings("false").enabled());
    }

    @Test
    void seedClubAcceptsTextbooksButRejectsElectronicsAndStaleScope() throws IOException {
        var categories = mock(CategoryMapper.class);
        var policy = new ClubScopePolicy(settings(null), categories);
        var club = new Club();
        club.id = 1;
        club.status = 1;
        club.acceptScope = "接收教材、学习资料、生活用品；不接收电子数码与贴身衣物";
        var category = new Category();
        category.status = 1;
        category.parentId = 1;
        when(categories.findById(11)).thenReturn(category);
        assertTrue(policy.accepts(club, 11));
        category.parentId = 2;
        when(categories.findById(21)).thenReturn(category);
        assertFalse(policy.accepts(club, 21));
        category.parentId = 1;
        club.acceptScope = "范围已更改";
        assertFalse(policy.accepts(club, 11));
    }
}
