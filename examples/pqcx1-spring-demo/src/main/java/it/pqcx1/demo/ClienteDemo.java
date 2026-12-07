package it.pqcx1.demo;

import it.pqcx1.http.HttqProtocol;
import it.pqcx1.spring.client.PqcxRestClient;
import java.math.BigDecimal;
import java.net.URI;
import java.security.PublicKey;
import java.time.LocalDate;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * Client d'esempio per la demo già avviata:
 * <pre>
 *   java -cp target\pqcx1-spring-demo-0.1.0-SNAPSHOT.jar -Dloader.main=it.pqcx1.demo.ClienteDemo ^
 *        org.springframework.boot.loader.launch.PropertiesLauncher [http://localhost:8080]
 * </pre>
 */
public final class ClienteDemo {

    private ClienteDemo() {}

    public static void main(String[] args) throws Exception {
        String base = args.length > 0 ? args[0] : "http://localhost:8080";
        PublicKey key = PqcxRestClient.fetchServerKey(URI.create(base));
        System.out.println("Chiave ML-KEM del server: id " + HttqProtocol.keyId(key));

        RestClient client = PqcxRestClient.builder(base, key).build();
        EsitoPagamento esito = client.post().uri("/api/pagamenti")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new RichiestaPagamento("IT60X0542811101000000123456",
                        new BigDecimal("99.90"), LocalDate.now().plusDays(1), "Prova HTTQ"))
                .retrieve()
                .body(EsitoPagamento.class);
        System.out.println("Esito (ricevuto cifrato, decifrato dal client): " + esito);
    }
}
