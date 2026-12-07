package it.pqcx1.demo;

import it.pqcx1.spring.PQCXController;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Esempio di controller cifrato: si scrive come un normale {@code @RestController}.
 * Decifratura, cifratura e conversione JSON (Jackson) sono gestite dalla libreria.
 */
@PQCXController
@RequestMapping("/api/pagamenti")
public class PagamentiController {

    private final Map<String, EsitoPagamento> archivio = new ConcurrentHashMap<>();

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EsitoPagamento crea(@RequestBody RichiestaPagamento richiesta) {
        String id = UUID.randomUUID().toString();
        String nota = richiesta.importo().signum() <= 0 ? "importo non valido" : null;
        EsitoPagamento esito = new EsitoPagamento(id, nota == null ? "ACCETTATO" : "RIFIUTATO",
                richiesta.importo(), richiesta.dataEsecuzione(), Instant.now(), nota);
        archivio.put(id, esito);
        return esito;
    }

    @GetMapping("/{id}")
    public EsitoPagamento leggi(@PathVariable String id) {
        EsitoPagamento esito = archivio.get(id);
        if (esito == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return esito;
    }
}
