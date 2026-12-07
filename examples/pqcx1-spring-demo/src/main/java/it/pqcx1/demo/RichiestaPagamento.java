package it.pqcx1.demo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Corpo JSON della richiesta. Le annotazioni Jackson funzionano come sempre: la cifratura
 * avviene sui byte JSON già prodotti, quindi non interferisce con la serializzazione.
 * <p>
 * Il package {@code com.fasterxml.jackson.annotation} è condiviso da Jackson 2 (Spring Boot 3)
 * e Jackson 3 (Spring Boot 4): lo stesso DTO funziona con entrambi.
 */
public record RichiestaPagamento(
        @JsonProperty("iban_beneficiario") String iban,
        BigDecimal importo,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd") LocalDate dataEsecuzione,
        String causale) {
}
