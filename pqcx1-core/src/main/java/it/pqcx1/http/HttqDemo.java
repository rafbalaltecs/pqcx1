package it.pqcx1.http;

import com.sun.net.httpserver.HttpServer;
import it.pqcx1.kem.MlKemLevel;
import it.pqcx1.kem.PqcCipher;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.time.Clock;
import java.util.HexFormat;

/**
 * Dimostrazione HTTQ su localhost.
 * <pre>
 *   java -cp pqcx1-core/target/pqcx1-core-0.1.0-SNAPSHOT.jar it.pqcx1.http.HttqDemo
 * </pre>
 * Per semplicità la demo usa HTTP in chiaro su 127.0.0.1, così si vede che il contenuto
 * resta illeggibile anche senza TLS. In produzione HTTQ va usato sopra HTTPS.
 */
public final class HttqDemo {

    private HttqDemo() {}

    public static void main(String[] args) throws Exception {
        KeyPair serverKeys = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
        HttpServer http = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        try (HttqServer server = new HttqServer(http, serverKeys)
                .handle("/api/echo", body -> ("Il server ha ricevuto: "
                        + new String(body, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8))) {
            server.start();
            URI base = URI.create("http://127.0.0.1:" + server.address().getPort());
            System.out.println("HTTQ demo - server su " + base);
            System.out.println("Chiave server ML-KEM-768, id " + HttqProtocol.keyId(serverKeys.getPublic()));

            byte[] secret = "Codice fiscale RSSMRA80A01H501U, IBAN di prova".getBytes(StandardCharsets.UTF_8);

            // Cosa vedrebbe un intermediario (proxy, CDN, log): solo byte cifrati.
            byte[] onTheWire = HttqProtocol.sealRequest(serverKeys.getPublic(), "POST", "/api/echo",
                    secret, Clock.systemUTC()).message();
            System.out.println();
            System.out.println("Messaggio in chiaro:          " + new String(secret, StandardCharsets.UTF_8));
            System.out.println("Corpo HTTP in transito:       " + onTheWire.length + " byte, inizio "
                    + HexFormat.of().formatHex(onTheWire, 0, 32) + "...");

            try (HttpClient http2 = HttpClient.newHttpClient()) {
                HttqClient client = HttqClient.fetchKey(http2, base);
                byte[] reply = client.post("/api/echo", secret);
                System.out.println("Risposta decifrata dal client: " + new String(reply, StandardCharsets.UTF_8));
            }
        }
    }
}
