package com.gremlinkitchen.mcpserver.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.gremlinkitchen.mcpserver.dto.IngredientRequest;
import com.gremlinkitchen.mcpserver.dto.Pantry;
import com.gremlinkitchen.mcpserver.dto.PantryIngredient;
import com.gremlinkitchen.mcpserver.dto.Profile;

/** HTTP client of the Gremlin Kitchen back end; HTTP and network errors propagate unchanged. */
@Component
public class GremlinKitchenApiClient {

    private static final String INGREDIENT_URI = "/api/pantry/ingredients/{id}";

    private final RestClient restClient;

    public GremlinKitchenApiClient(RestClient.Builder builder,
            @Value("${gremlinkitchen.api.base-url}") String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
    }

    public Pantry getPantry() {
        return restClient.get().uri("/api/pantry").retrieve().body(Pantry.class);
    }

    public PantryIngredient addIngredient(IngredientRequest request) {
        return restClient.post().uri("/api/pantry/ingredients").body(request).retrieve()
                .body(PantryIngredient.class);
    }

    public PantryIngredient updateIngredient(String id, IngredientRequest request) {
        return restClient.put().uri(INGREDIENT_URI, id).body(request).retrieve().body(PantryIngredient.class);
    }

    public void deleteIngredient(String id) {
        restClient.delete().uri(INGREDIENT_URI, id).retrieve().toBodilessEntity();
    }

    public Profile getProfile() {
        return restClient.get().uri("/api/profile").retrieve().body(Profile.class);
    }

    public Profile updateProfile(Profile profile) {
        return restClient.put().uri("/api/profile").body(profile).retrieve().body(Profile.class);
    }
}
