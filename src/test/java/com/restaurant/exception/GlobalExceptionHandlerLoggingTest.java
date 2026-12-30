package com.restaurant.exception;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Rejected request values can be passwords or login codes, so they must not reach the log. */
@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerLoggingTest {

    record Login(@Size(min = 30) String password, Integer attempts) {}

    @RestController
    static class Probe {
        @PostMapping("/probe")
        void accept(@Valid @RequestBody Login body) {}
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Probe())
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void validationErrorLogsTheFieldButNotItsValue(CapturedOutput output) throws Exception {
        send("{\"password\":\"visible-only-to-user\"}");
        assertThat(output).contains("password Size").doesNotContain("visible-only-to-user");
    }

    @Test
    void malformedBodyIsNotEchoed(CapturedOutput output) throws Exception {
        send("{\"attempts\":\"visible-only-to-user\"}");
        assertThat(output).contains("Malformed request body").doesNotContain("visible-only-to-user");
    }

    private void send(String json) throws Exception {
        mvc.perform(post("/probe").contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().isBadRequest());
    }
}
