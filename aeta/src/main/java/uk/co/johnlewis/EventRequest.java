package uk.co.johnlewis;

import jakarta.validation.constraints.AssertTrue;
import tools.jackson.databind.JsonNode;

public record EventRequest(JsonNode sessionId, JsonNode event) {
    @AssertTrue(message = "sessionId must be a nonblank JSON string")
    public boolean isSessionIdValid() {
        return sessionId != null && sessionId.isString() && !sessionId.asString().isBlank();
    }

    @AssertTrue(message = "event must be a JSON object")
    public boolean isEventValid() {
        return event != null && event.isObject();
    }
}
