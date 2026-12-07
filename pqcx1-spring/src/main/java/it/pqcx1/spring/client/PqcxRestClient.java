package it.pqcx1.spring.client;

import it.pqcx1.http.HttqClient;
import it.pqcx1.kem.PqcCryptoException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.security.PublicKey;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Creazione di {@link RestClient} che parlano HTTQ con un server {@code @PQCXController}.
 * <pre>
 * PublicKey key = PqcxRestClient.fetchServerKey(URI.create("https://api.esempio.it"));
 * RestClient client = PqcxRestClient.builder("https://api.esempio.it", key).build();
 *
 * EsitoPagamento esito = client.post().uri("/api/pagamenti")
 *         .contentType(MediaType.APPLICATION_JSON)
 *         .body(new RichiestaPagamento(...))      // serializzato da Jackson, poi cifrato
 *         .retrieve()
 *         .body(EsitoPagamento.class);           // decifrato, poi deserializzato da Jackson
 * </pre>
 */
public final class PqcxRestClient {

    private PqcxRestClient() {}

    /**
     * Builder già configurato con l'interceptor HTTQ. Usa il client HTTP del JDK, che
     * supporta un corpo anche nelle richieste GET (necessario per cifrarle).
     */
    public static RestClient.Builder builder(String baseUrl, PublicKey serverKey) {
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(new JdkClientHttpRequestFactory())
                .requestInterceptor(new PqcxClientInterceptor(serverKey));
    }

    /**
     * Scarica la chiave pubblica da {@code /.well-known/httq-key}. L'autenticità della chiave
     * dipende da HTTPS: usare un URL https, oppure distribuire la chiave con l'applicazione.
     */
    public static PublicKey fetchServerKey(URI baseUrl) throws IOException, InterruptedException {
        try (HttpClient http = HttpClient.newHttpClient()) {
            return HttqClient.fetchKey(http, baseUrl).serverKey();
        } catch (PqcCryptoException e) {
            throw new IOException("chiave HTTQ del server non valida", e);
        }
    }
}
