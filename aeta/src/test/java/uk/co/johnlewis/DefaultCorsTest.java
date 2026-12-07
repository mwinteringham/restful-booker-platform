package uk.co.johnlewis.aeta;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DefaultCorsTest {
    @Autowired
    private MockMvc mvc;

    @Test
    void deniesUnlistedCrossOriginRequestsByDefault() throws Exception {
        mvc.perform(options("/event").header("Origin", "https://page.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
        mvc.perform(post("/event").header("Origin", "https://page.example")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"a\",\"event\":{}}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void allowsLocalRecorderByDefault() throws Exception {
        mvc.perform(options("/event").header("Origin", "http://localhost:3003")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3003"));
        mvc.perform(post("/event").header("Origin", "http://localhost:3003")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"a\",\"event\":{}}"))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3003"));
    }

    @Test
    void acceptsSameOriginRequests() throws Exception {
        mvc.perform(post("/event").header("Origin", "http://localhost")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"a\",\"event\":{}}"))
                .andExpect(status().isNoContent());
    }
}
