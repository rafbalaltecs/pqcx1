package it.pqcx1.spring;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.context.annotation.Import;

/**
 * Attiva HTTQ in un'applicazione Spring MVC: registra il filtro che decifra le richieste
 * e cifra le risposte, il controllo sugli endpoint {@link PqcxEncrypted} e la pubblicazione
 * della chiave su {@code /.well-known/httq-key}.
 * <p>
 * Le chiavi del server si forniscono con un bean {@link PqcxKeys}; in sua assenza viene
 * generata una coppia temporanea (valida solo fino al riavvio, sconsigliata in produzione).
 * <p>
 * Con Spring Boot il filtro viene registrato automaticamente. Senza Spring Boot va registrato
 * nel contenitore servlet (es. con {@code DelegatingFilterProxy("pqcxFilter")}).
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Import(PqcxConfiguration.class)
public @interface EnablePQCX {
}
