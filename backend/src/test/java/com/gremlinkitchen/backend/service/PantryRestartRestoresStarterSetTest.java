package com.gremlinkitchen.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import javax.sql.DataSource;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * FR-018 / SC-008, end to end: edits made through the HTTP API are committed (no test transaction),
 * then re-running the seed script (what a restart does) brings back exactly the starter set.
 * Complements StarterPantrySeedTest, which modifies the table directly with SQL.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:pantry-restart-test;DB_CLOSE_DELAY=-1")
class PantryRestartRestoresStarterSetTest {

    private static final String COLLECTION = "/api/pantry/ingredients";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        reseed();
    }

    @Test
    void reseedingAfterCreateUpdateAndDeleteRestoresExactlyTheStarterSet() throws Exception {
        List<String> starterSnapshot = snapshot();
        String starterPantry = readPantryBody();

        String createdId = JsonPath.read(
                json(post(COLLECTION), "{\"name\":\"Extra\",\"quantity\":1,\"unit\":\"g\"}"), "$.id");
        String starterId = jdbcTemplate.queryForObject(
                "SELECT CAST(id AS VARCHAR) FROM pantry_ingredient WHERE name = 'Sel'", String.class);
        String otherId = jdbcTemplate.queryForObject(
                "SELECT CAST(id AS VARCHAR) FROM pantry_ingredient WHERE name = 'Pâtes'", String.class);
        json(put(COLLECTION + "/" + otherId), "{\"name\":\"Pâtes\",\"quantity\":999,\"unit\":\"l\"}");
        mockMvc.perform(delete(COLLECTION + "/" + starterId)).andExpect(status().isNoContent());
        assertThat(createdId).isNotBlank();
        assertThat(snapshot()).isNotEqualTo(starterSnapshot);
        assertThat(readPantryBody()).isNotEqualTo(starterPantry);

        reseed();

        assertThat(snapshot()).isEqualTo(starterSnapshot);
        assertThat(JsonPath.<List<String>>read(readPantryBody(), "$.ingredients[*].name"))
                .containsExactlyInAnyOrderElementsOf(JsonPath.<List<String>>read(starterPantry, "$.ingredients[*].name"));
    }

    private String json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, String body)
            throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private String readPantryBody() throws Exception {
        return mockMvc.perform(get("/api/pantry")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private void reseed() {
        new ResourceDatabasePopulator(new ClassPathResource("data.sql")).execute(dataSource);
    }

    private List<String> snapshot() {
        return jdbcTemplate.queryForList(
                "SELECT name || '|' || quantity || '|' || unit FROM pantry_ingredient ORDER BY name",
                String.class);
    }
}
