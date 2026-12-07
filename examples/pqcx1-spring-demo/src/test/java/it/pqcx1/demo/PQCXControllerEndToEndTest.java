package it.pqcx1.demo;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.pqcx1.http.HttqProtocol;
import it.pqcx1.spring.PqcxFilter;
import it.pqcx1.spring.PqcxKeys;
import it.pqcx1.spring.client.PqcxRestClient;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.PublicKey;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootVersion;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Avvia la demo su una porta libera e la chiama come farebbe un client reale.
 * Non usa le utility di test di Spring Boot, che cambiano fra Boot 3 e Boot 4:
 * lo stesso test gira con entrambe le versioni.
 */
class PQCXControllerEndToEndTest {

    private static final Path KEYS_DIR = Path.of("target", "test-keys");
    private static ConfigurableApplicationContext app;
    private static String base;
    private static PublicKey serverKey;
    private static RestClient client;
    private static HttpClient http;

    @BeforeAll
    static void start() throws Exception {
        app = SpringApplication.run(DemoApplication.class,
                "--server.port=0", "--pqcx.keys-dir=" + KEYS_DIR, "--spring.main.banner-mode=off");
        base = "http://127.0.0.1:" + app.getEnvironment().getProperty("local.server.port");
        System.out.println("Spring Boot " + SpringBootVersion.getVersion() + " su " + base);
        serverKey = PqcxRestClient.fetchServerKey(URI.create(base));
        client = PqcxRestClient.builder(base, serverKey).build();
        http = HttpClient.newHttpClient();
    }

    @AfterAll
    static void stop() {
        http.close();
        app.close();
    }

    @Test
    void publishedKeyIsTheConfiguredOne() {
        assertArrayEquals(PqcxKeys.loadOrCreate(KEYS_DIR).keyPair().getPublic().getEncoded(),
                serverKey.getEncoded());
    }

    @Test
    void createAndReadPaymentThroughRestClient() {
        RichiestaPagamento richiesta = new RichiestaPagamento("IT60X0542811101000000123456",
                new BigDecimal("150.75"), LocalDate.of(2026, 12, 31), "Fattura 42");

        EsitoPagamento creato = client.post().uri("/api/pagamenti")
                .contentType(MediaType.APPLICATION_JSON)
                .body(richiesta)
                .retrieve()
                .body(EsitoPagamento.class);

        assertNotNull(creato);
        assertEquals("ACCETTATO", creato.stato());
        assertEquals(new BigDecimal("150.75"), creato.importo());
        assertEquals(LocalDate.of(2026, 12, 31), creato.dataEsecuzione());

        EsitoPagamento letto = client.get().uri("/api/pagamenti/{id}", creato.id())
                .retrieve()
                .body(EsitoPagamento.class);
        assertEquals(creato, letto);
    }

    @Test
    void jacksonAnnotationsApplyInsideTheEncryptedBody() throws Exception {
        String json = """
                {"iban_beneficiario":"IT60X0542811101000000123456","importo":0,
                 "dataEsecuzione":"2027-01-15","causale":"prova"}""";
        HttqProtocol.SealedRequest sealed = HttqProtocol.sealRequest(serverKey, "POST", "/api/pagamenti",
                json.getBytes(StandardCharsets.UTF_8), Clock.systemUTC());
        HttpResponse<byte[]> resp = http.send(HttpRequest.newBuilder(URI.create(base + "/api/pagamenti"))
                        .header("Content-Type", HttqProtocol.REQUEST_CONTENT_TYPE)
                        .header(PqcxFilter.INNER_CONTENT_TYPE_HEADER, "application/json")
                        .POST(HttpRequest.BodyPublishers.ofByteArray(sealed.message())).build(),
                HttpResponse.BodyHandlers.ofByteArray());

        assertEquals(201, resp.statusCode());
        String out = new String(sealed.openResponse(resp.body()), StandardCharsets.UTF_8);
        assertTrue(out.contains("\"stato\":\"RIFIUTATO\""), out);
        assertTrue(out.contains("\"dataEsecuzione\":\"2027-01-15\""), out);     // @JsonFormat
        assertTrue(out.contains("\"nota\":\"importo non valido\""), out);
    }

    @Test
    void nullFieldsAreOmitted() throws Exception {
        String json = "{\"iban_beneficiario\":\"IT00\",\"importo\":5,\"dataEsecuzione\":\"2027-01-15\"}";
        HttqProtocol.SealedRequest sealed = HttqProtocol.sealRequest(serverKey, "POST", "/api/pagamenti",
                json.getBytes(StandardCharsets.UTF_8), Clock.systemUTC());
        HttpResponse<byte[]> resp = http.send(HttpRequest.newBuilder(URI.create(base + "/api/pagamenti"))
                        .header("Content-Type", HttqProtocol.REQUEST_CONTENT_TYPE)
                        .POST(HttpRequest.BodyPublishers.ofByteArray(sealed.message())).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        String out = new String(sealed.openResponse(resp.body()), StandardCharsets.UTF_8);
        assertFalse(out.contains("nota"), out);                                    // @JsonInclude(NON_NULL)
    }

    @Test
    void trafficOnTheWireIsEncrypted() throws Exception {
        byte[] json = "{\"iban_beneficiario\":\"IT00SEGRETO\",\"importo\":1,\"dataEsecuzione\":\"2027-01-01\"}"
                .getBytes(StandardCharsets.UTF_8);
        HttqProtocol.SealedRequest sealed = HttqProtocol.sealRequest(serverKey, "POST", "/api/pagamenti",
                json, Clock.systemUTC());
        assertFalse(new String(sealed.message(), StandardCharsets.ISO_8859_1).contains("SEGRETO"));

        HttpResponse<byte[]> resp = http.send(HttpRequest.newBuilder(URI.create(base + "/api/pagamenti"))
                        .header("Content-Type", HttqProtocol.REQUEST_CONTENT_TYPE)
                        .POST(HttpRequest.BodyPublishers.ofByteArray(sealed.message())).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(HttqProtocol.RESPONSE_CONTENT_TYPE, resp.headers().firstValue("Content-Type").orElse(""));
        assertFalse(new String(resp.body(), StandardCharsets.ISO_8859_1).contains("ACCETTATO"));
    }

    @Test
    void plainJsonIsRejectedByEncryptedController() throws Exception {
        HttpResponse<String> resp = http.send(HttpRequest.newBuilder(URI.create(base + "/api/pagamenti"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{\"importo\":1}")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(415, resp.statusCode());
    }

    @Test
    void tamperedRequestIsRejected() throws Exception {
        byte[] msg = HttqProtocol.sealRequest(serverKey, "POST", "/api/pagamenti",
                "{}".getBytes(StandardCharsets.UTF_8), Clock.systemUTC()).message();
        msg[msg.length - 1] ^= 1;
        HttpResponse<Void> resp = http.send(HttpRequest.newBuilder(URI.create(base + "/api/pagamenti"))
                        .header("Content-Type", HttqProtocol.REQUEST_CONTENT_TYPE)
                        .POST(HttpRequest.BodyPublishers.ofByteArray(msg)).build(),
                HttpResponse.BodyHandlers.discarding());
        assertEquals(400, resp.statusCode());
    }

    @Test
    void unknownPaymentGives404() {
        RestClientResponseException e = assertThrows(RestClientResponseException.class,
                () -> client.get().uri("/api/pagamenti/{id}", "inesistente").retrieve().body(EsitoPagamento.class));
        assertEquals(404, e.getStatusCode().value());
    }

    @Test
    void ordinaryControllerStillWorksInPlain() throws Exception {
        HttpResponse<String> resp = http.send(HttpRequest.newBuilder(URI.create(base + "/api/info")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, resp.statusCode());
        assertTrue(resp.body().contains("demo PQC-X1"), resp.body());
    }
}
