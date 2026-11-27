package com.gremlinkitchen.backend.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import com.gremlinkitchen.backend.BackendApplication;
import com.gremlinkitchen.backend.dto.ProfileDto;
import com.gremlinkitchen.backend.service.ProfileService;

/**
 * FR-001 : the stored profile outlives a reload of the application context and is untouched by the
 * pantry seed script. Limit : the in-memory database lives as long as the JVM, so this simulates a
 * restart (second context on the same database, seed replayed) but is not a real process restart on
 * the file database.
 */
@SpringBootTest(properties = "spring.datasource.url=" + ProfilePersistenceTest.URL)
class ProfilePersistenceTest {

    static final String URL = "jdbc:h2:mem:profile-persistence-test;DB_CLOSE_DELAY=-1";

    @Autowired
    private ProfileService service;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void profileIsNotTouchedByTheSeedScript() {
        service.replaceProfile(new ProfileDto(List.of("lait", "gluten")));

        new ResourceDatabasePopulator(new ClassPathResource("data.sql")).execute(dataSource);

        assertThat(service.readProfile().allergens()).containsExactly("lait", "gluten");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM profile_allergen", Integer.class)).isEqualTo(2);
    }

    @Test
    void profileSurvivesAContextReload() {
        service.replaceProfile(new ProfileDto(List.of("arachide", "soja")));

        try (ConfigurableApplicationContext reloaded = new SpringApplicationBuilder(BackendApplication.class)
                .web(WebApplicationType.NONE)
                .run("--spring.datasource.url=" + URL)) {
            assertThat(reloaded.getBean(ProfileService.class).readProfile().allergens())
                    .containsExactly("arachide", "soja");
        }
    }
}
