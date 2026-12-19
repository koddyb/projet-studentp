package fr.iris.formation.inscription;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.deser.std.StdDeserializer;

public record NoteUpdate(
        @NotNull @DecimalMin("0") @DecimalMax("20") @Digits(integer = 2, fraction = 2)
        @JsonDeserialize(using = NumberOnly.class) BigDecimal note) {

    /** The contract expects a JSON number, but Jackson would also accept the text "15" by default. */
    static class NumberOnly extends StdDeserializer<BigDecimal> {

        NumberOnly() {
            super(BigDecimal.class);
        }

        @Override
        public BigDecimal deserialize(JsonParser parser, DeserializationContext context) {
            if (!parser.currentToken().isNumeric()) {
                return (BigDecimal) context.handleUnexpectedToken(BigDecimal.class, parser);
            }
            return parser.getDecimalValue();
        }
    }
}
