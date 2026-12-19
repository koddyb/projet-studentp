package fr.iris.formation.common;

import java.io.IOException;

import com.mongodb.MongoException;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.WebUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private final TestController controller = new TestController();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void businessExceptionReturnsStandardError() throws Exception {
        mvc.perform(post("/test/conflict?unused=value"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Conflit métier."))
                .andExpect(jsonPath("$.path").value("/test/conflict"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(0)));
    }

    @Test
    void invalidRequestIdentifiesFields() throws Exception {
        mvc.perform(post("/test/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nom\":\"\",\"email\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.path").value("/test/validation"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(2)))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'nom')].message").value("Nom requis"))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'email')].message").value("Email requis"));
    }

    @Test
    void unreadableBodyReturnsErrorWithoutInternalDetails() throws Exception {
        mvc.perform(post("/test/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("La requête est invalide."))
                .andExpect(jsonPath("$.fieldErrors", hasSize(0)));
    }

    @ParameterizedTest
    @CsvSource({
            "112, '', 409, CONFLICT",
            "251, TransientTransactionError, 409, CONFLICT",
            // The transaction may have been committed: asking the user to try again would be wrong
            "112, UnknownTransactionCommitResult, 500, INTERNAL_ERROR",
            "11000, '', 500, INTERNAL_ERROR"
    })
    void mongoErrorIsAConflictOnlyWhenNothingWasWritten(int mongoCode, String label, int status, String code)
            throws Exception {
        mvc.perform(post("/test/mongo").param("code", String.valueOf(mongoCode)).param("label", label))
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(content().string(not(containsString("detail-interne"))));
    }

    @Test
    void responseAlreadyBeingSentIsNotRewritten() throws Exception {
        assertThatThrownBy(() -> mvc.perform(post("/test/committed"))).hasRootCauseMessage("detail-interne");
        assertThat(controller.committed.getContentAsString()).isEqualTo("debut");
    }

    @RestController
    static class TestController {

        private MockHttpServletResponse committed;

        @PostMapping("/test/committed")
        void committed(HttpServletResponse response) throws IOException {
            committed = WebUtils.getNativeResponse(response, MockHttpServletResponse.class);
            response.getWriter().write("debut");
            response.flushBuffer();
            throw new IllegalStateException("detail-interne");
        }

        @PostMapping("/test/mongo")
        void mongo(@RequestParam int code, @RequestParam String label) {
            MongoException cause = new MongoException(code, "detail-interne");
            if (!label.isEmpty()) {
                cause.addLabel(label);
            }
            throw new TransactionSystemException("detail-interne", new IllegalStateException(cause));
        }

        @PostMapping("/test/conflict")
        void conflict() {
            throw new BusinessException(HttpStatus.CONFLICT, "CONFLICT", "Conflit métier.");
        }

        @PostMapping("/test/validation")
        void validate(@Valid @RequestBody TestRequest request) {
        }
    }

    record TestRequest(
            @NotBlank(message = "Nom requis") String nom,
            @NotBlank(message = "Email requis") String email) {
    }
}
