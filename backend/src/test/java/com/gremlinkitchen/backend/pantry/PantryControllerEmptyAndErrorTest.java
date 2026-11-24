package com.gremlinkitchen.backend.pantry;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PantryController.class)
class PantryControllerEmptyAndErrorTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PantryService pantryService;

    @Test
    void returnsOkWithEmptyListWhenPantryIsEmpty() throws Exception {
        given(pantryService.readPantry()).willReturn(new PantryResponse(List.of()));

        mockMvc.perform(get("/api/pantry"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"ingredients\":[]}", true));
    }
}
