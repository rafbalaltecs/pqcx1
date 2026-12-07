package it.pqcx1.demo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Corpo JSON della risposta (serializzato da Jackson, poi cifrato). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EsitoPagamento(
        String id,
        String stato,
        BigDecimal importo,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd") LocalDate dataEsecuzione,
        Instant registratoIl,
        String nota) {
}
