package it.pqcx1.spring;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.core.annotation.AliasFor;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller REST i cui endpoint comunicano solo con cifratura post-quantistica HTTQ
 * (ML-KEM-768 + AES-256-GCM).
 * <p>
 * Equivale a {@link RestController} + {@link PqcxEncrypted}:
 * <ul>
 *   <li>il corpo JSON della richiesta arriva al metodo già decifrato e viene
 *       deserializzato da Jackson come in un controller normale;</li>
 *   <li>l'oggetto restituito viene serializzato da Jackson e poi cifrato;</li>
 *   <li>le richieste non cifrate vengono rifiutate con HTTP 415.</li>
 * </ul>
 * <pre>
 * &#64;PQCXController
 * &#64;RequestMapping("/api/pagamenti")
 * class PagamentiController {
 *     &#64;PostMapping
 *     EsitoPagamento crea(&#64;RequestBody RichiestaPagamento richiesta) { ... }
 * }
 * </pre>
 * Richiede {@link EnablePQCX} sulla configurazione dell'applicazione.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@RestController
@PqcxEncrypted
public @interface PQCXController {

    /** Nome del bean, come in {@link RestController#value()}. */
    @AliasFor(annotation = RestController.class)
    String value() default "";
}
