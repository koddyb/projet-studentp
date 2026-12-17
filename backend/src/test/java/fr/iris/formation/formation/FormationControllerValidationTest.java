package fr.iris.formation.formation;

import fr.iris.formation.common.GlobalExceptionHandler;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FormationControllerValidationTest {

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new FormationController(mock(FormationService.class)))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @ParameterizedTest
    @CsvSource({"niveau,INVALID", "statut,INVALID", "page,abc", "size,abc"})
    void invalidQueryParameterReturnsStandardValidationError(String parameter, String value) throws Exception {
        mvc.perform(get("/formations").param(parameter, value))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("La requête est invalide."))
                .andExpect(jsonPath("$.path").value("/formations"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(0)));
    }
}
