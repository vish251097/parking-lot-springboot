package com.kairiz.parking;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ParkingHttpTest {
    @Autowired private MockMvc mvc;

    @Test void backendDoesNotServeFrontendAssets() throws Exception {
        for (String path : new String[]{"/", "/index.html", "/app.js", "/styles.css", "/defects.html"}) {
            mvc.perform(get(path)).andExpect(status().isNotFound());
        }
    }

    @Test void rejectsInvalidEntryAndReturnsReadableError() throws Exception {
        mvc.perform(post("/api/parking/entries").contentType("application/json").content("{\"plate\":\"\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").isNotEmpty());
    }
}
