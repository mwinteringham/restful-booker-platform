package uk.co.johnlewis.aeta;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "aeta.cors.allowed-origins=https://page.example,https://other.example")
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class EventControllerTest {
    @Autowired
    private MockMvc mvc;

    @Test
    void logsFlexibleEventsWithTheirSessionIds(CapturedOutput output) throws Exception {
        mvc.perform(post("/event").contentType(MediaType.APPLICATION_JSON).content("""
                {"sessionId":"session-a","event":{"type":"click","target":{"id":"button"},"path":[1,null,true]}}
                """))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        mvc.perform(post("/event").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"session-b\",\"event\":{}}"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/event").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"session-a\",\"event\":{\"type\":\"scroll\"}}"))
                .andExpect(status().isNoContent());

        assertThat(output.getOut())
                .contains("DOM event sessionId=\"session-a\" event={\"type\":\"click\",\"target\":{\"id\":\"button\"},\"path\":[1,null,true]}")
                .contains("DOM event sessionId=\"session-b\" event={}")
                .contains("DOM event sessionId=\"session-a\" event={\"type\":\"scroll\"}");
    }

    @Test
    void escapesLineBreaksInLogs(CapturedOutput output) throws Exception {
        mvc.perform(post("/event").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"session\\r\\nforged\",\"event\":{\"text\":\"first\\nsecond\"}}"))
                .andExpect(status().isNoContent());

        assertThat(output.getOut())
                .contains("DOM event sessionId=\"session\\r\\nforged\" event={\"text\":\"first\\nsecond\"}")
                .doesNotContain("session\r\nforged", "first\nsecond");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"event\":{}}",
            "{\"sessionId\":null,\"event\":{}}",
            "{\"sessionId\":\"\",\"event\":{}}",
            "{\"sessionId\":\" \\t\\n\",\"event\":{}}",
            "{\"sessionId\":123,\"event\":{}}",
            "{\"sessionId\":true,\"event\":{}}",
            "{\"sessionId\":[],\"event\":{}}",
            "{\"sessionId\":{},\"event\":{}}",
            "{\"sessionId\":\"a\"}",
            "{\"sessionId\":\"a\",\"event\":null}",
            "{\"sessionId\":\"a\",\"event\":[]}",
            "{\"sessionId\":\"a\",\"event\":\"click\"}",
            "{\"sessionId\":\"a\",\"event\":12}",
            "{\"sessionId\":\"a\",\"event\":true}",
            "[{\"sessionId\":\"a\",\"event\":{}}]",
            "null",
            "true",
            "\"event\"",
            "{\"sessionId\":",
            ""
    })
    void rejectsInvalidPayloadsWithoutLoggingAnEvent(String body, CapturedOutput output) throws Exception {
        mvc.perform(post("/event").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        assertThat(output.getOut()).doesNotContain("DOM event sessionId=");
    }

    @Test
    void rejectsUnsupportedContentType() throws Exception {
        mvc.perform(post("/event").contentType(MediaType.TEXT_PLAIN)
                        .content("{\"sessionId\":\"a\",\"event\":{}}"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void doesNotLogRejectedFieldValues(CapturedOutput output) throws Exception {
        mvc.perform(post("/event").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"a\",\"event\":\"private-rejected-value\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        assertThat(output.getAll()).doesNotContain("private-rejected-value");
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://page.example", "https://other.example"})
    void allowsConfiguredOriginsAndPreflights(String origin) throws Exception {
        mvc.perform(options("/event").header("Origin", origin)
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", origin))
                .andExpect(header().string("Access-Control-Allow-Methods", "POST"))
                .andExpect(header().string("Access-Control-Allow-Headers", "content-type"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));

        mvc.perform(post("/event").header("Origin", origin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"a\",\"event\":{}}"))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Access-Control-Allow-Origin", origin));
    }

    @Test
    void rejectsUnlistedOriginWithoutLoggingAnEvent(CapturedOutput output) throws Exception {
        mvc.perform(options("/event").header("Origin", "https://unlisted.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
        mvc.perform(post("/event").header("Origin", "https://unlisted.example")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"a\",\"event\":{}}"))
                .andExpect(status().isForbidden());

        assertThat(output.getOut()).doesNotContain("DOM event sessionId=");
    }

    @Test
    void rejectsUnconfiguredCorsMethodsAndHeaders() throws Exception {
        mvc.perform(options("/event").header("Origin", "https://page.example")
                        .header("Access-Control-Request-Method", "DELETE"))
                .andExpect(status().isForbidden());
        mvc.perform(options("/event").header("Origin", "https://page.example")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "X-Unlisted"))
                .andExpect(status().isForbidden());
        mvc.perform(options("/other").header("Origin", "https://page.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
