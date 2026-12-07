package it.pqcx1.spring;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Richiede la cifratura HTTQ per un singolo metodo o per tutti i metodi di un controller.
 * <p>
 * Utile per proteggere solo alcuni endpoint di un {@code @RestController} esistente.
 * Per un controller interamente cifrato usare {@link PQCXController}.
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface PqcxEncrypted {
}
