package uk.co.johnlewis;

import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

@RestController
public class EventController {
    private static final Logger log = LoggerFactory.getLogger(EventController.class);

    @PostMapping(path = "/event", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void receive(@Valid @RequestBody EventRequest request) {
        log.info("DOM event sessionId={} event={}", request.sessionId(), request.event());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail invalidEvent() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "sessionId must be a nonblank JSON string and event must be a JSON object");
    }
}
