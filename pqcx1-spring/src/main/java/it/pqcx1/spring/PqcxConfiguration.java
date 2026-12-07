package it.pqcx1.spring;

import it.pqcx1.http.HttqProtocol;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Configurazione importata da {@link EnablePQCX}. Usa solo API di Spring Framework
 * (nessuna dipendenza da Spring Boot), quindi funziona con Spring 6.2+ e 7.x.
 */
@Configuration(proxyBeanMethods = false)
public class PqcxConfiguration implements WebMvcConfigurer {

    private static final Log log = LogFactory.getLog(PqcxConfiguration.class);

    @Bean
    public PqcxFilter pqcxFilter(ObjectProvider<PqcxKeys> keys) {
        PqcxKeys k = keys.getIfAvailable();
        if (k == null) {
            log.warn("Nessun bean PqcxKeys: generata una chiave HTTQ temporanea, valida fino al riavvio. "
                    + "Definire un bean PqcxKeys per l'uso reale.");
            k = PqcxKeys.generate();
        }
        log.info("HTTQ attivo, chiave ML-KEM-768 id " + HttqProtocol.keyId(k.keyPair().getPublic()));
        return new PqcxFilter(k);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new PqcxEnforcementInterceptor());
    }
}
