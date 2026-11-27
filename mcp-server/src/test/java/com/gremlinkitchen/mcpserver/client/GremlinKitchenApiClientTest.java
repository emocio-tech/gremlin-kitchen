package com.gremlinkitchen.mcpserver.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import com.gremlinkitchen.mcpserver.dto.IngredientRequest;
import com.gremlinkitchen.mcpserver.dto.Pantry;
import com.gremlinkitchen.mcpserver.dto.PantryIngredient;
import com.gremlinkitchen.mcpserver.dto.Profile;
import com.gremlinkitchen.mcpserver.dto.UnitValue;

class GremlinKitchenApiClientTest {

    private static final String BASE_URL = "http://back.test";

    private MockRestServiceServer server;
    private GremlinKitchenApiClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new GremlinKitchenApiClient(builder, BASE_URL);
    }

    @Test
    void getPantryReadsIngredients() {
        server.expect(requestTo(BASE_URL + "/api/pantry")).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"ingredients":[{"id":"a1b2c3d4","name":"farine","quantity":500,"unit":"g"}]}""",
                        MediaType.APPLICATION_JSON));

        Pantry pantry = client.getPantry();

        assertThat(pantry.ingredients()).containsExactly(
                new PantryIngredient("a1b2c3d4", "farine", new BigDecimal("500"), UnitValue.G));
        server.verify();
    }

    @Test
    void getPantryReadsEmptyPantry() {
        server.expect(requestTo(BASE_URL + "/api/pantry"))
                .andRespond(withSuccess("{\"ingredients\":[]}", MediaType.APPLICATION_JSON));

        assertThat(client.getPantry().ingredients()).isEmpty();
    }

    @Test
    void addIngredientPostsLowercaseUnit() {
        server.expect(requestTo(BASE_URL + "/api/pantry/ingredients")).andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.name").value("farine"))
                .andExpect(jsonPath("$.quantity").value(500))
                .andExpect(jsonPath("$.unit").value("g"))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body("""
                        {"id":"a1b2c3d4","name":"farine","quantity":500,"unit":"g"}"""));

        PantryIngredient created = client.addIngredient(
                new IngredientRequest("farine", new BigDecimal("500"), UnitValue.G));

        assertThat(created.id()).isEqualTo("a1b2c3d4");
        assertThat(created.unit()).isEqualTo(UnitValue.G);
        server.verify();
    }

    @Test
    void addIngredientSerializesTablespoonUnit() {
        server.expect(requestTo(BASE_URL + "/api/pantry/ingredients"))
                .andExpect(jsonPath("$.unit").value("tbsp"))
                .andRespond(withSuccess("""
                        {"id":"x","name":"sucre","quantity":2,"unit":"tbsp"}""", MediaType.APPLICATION_JSON));

        client.addIngredient(new IngredientRequest("sucre", new BigDecimal("2"), UnitValue.TBSP));

        server.verify();
    }

    @Test
    void updateIngredientPutsToIdUrl() {
        server.expect(requestTo(BASE_URL + "/api/pantry/ingredients/a1b2c3d4")).andExpect(method(HttpMethod.PUT))
                .andExpect(jsonPath("$.quantity").value(750))
                .andRespond(withSuccess("""
                        {"id":"a1b2c3d4","name":"farine","quantity":750,"unit":"g"}""", MediaType.APPLICATION_JSON));

        PantryIngredient updated = client.updateIngredient("a1b2c3d4",
                new IngredientRequest("farine", new BigDecimal("750"), UnitValue.G));

        assertThat(updated.quantity()).isEqualByComparingTo("750");
        server.verify();
    }

    @Test
    void deleteIngredientCallsDelete() {
        server.expect(requestTo(BASE_URL + "/api/pantry/ingredients/a1b2c3d4"))
                .andExpect(method(HttpMethod.DELETE)).andRespond(withNoContent());

        client.deleteIngredient("a1b2c3d4");

        server.verify();
    }

    @Test
    void getProfileReadsAllergens() {
        server.expect(requestTo(BASE_URL + "/api/profile")).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"allergens\":[\"arachide\",\"gluten\",\"lactose\"]}",
                        MediaType.APPLICATION_JSON));

        assertThat(client.getProfile().allergens()).containsExactly("arachide", "gluten", "lactose");
    }

    @Test
    void updateProfilePutsAllergens() {
        server.expect(requestTo(BASE_URL + "/api/profile")).andExpect(method(HttpMethod.PUT))
                .andExpect(jsonPath("$.allergens[0]").value("gluten"))
                .andRespond(withSuccess("{\"allergens\":[\"gluten\"]}", MediaType.APPLICATION_JSON));

        Profile saved = client.updateProfile(new Profile(List.of("gluten")));

        assertThat(saved.allergens()).containsExactly("gluten");
        server.verify();
    }

    @Test
    void httpErrorsPropagateAsRestClientResponseException() {
        server.expect(requestTo(BASE_URL + "/api/pantry/ingredients/unknown")).andExpect(method(HttpMethod.DELETE))
                .andRespond(withResourceNotFound().contentType(MediaType.APPLICATION_JSON).body("""
                        {"code":"INGREDIENT_NOT_FOUND","message":"Introuvable."}"""));

        assertThatThrownBy(() -> client.deleteIngredient("unknown"))
                .isInstanceOfSatisfying(RestClientResponseException.class,
                        e -> assertThat(e.getStatusCode().value()).isEqualTo(404));
    }
}
