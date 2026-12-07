package it.pqcx1.http;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import it.pqcx1.kem.MlKemLevel;
import it.pqcx1.kem.PqcCipher;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HttqServerClientTest {

    private KeyPair keys;
    private HttqServer server;
    private HttpClient http;
    private URI base;

    @BeforeEach
    void start() throws Exception {
        keys = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
        server = new HttqServer(HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0), keys)
                .handle("/echo", body -> body)
                .handle("/fail", body -> { throw new IllegalStateException("errore applicativo"); });
        server.start();
        base = URI.create("http://127.0.0.1:" + server.address().getPort());
        http = HttpClient.newHttpClient();
    }

    @AfterEach
    void stop() {
        http.close();
        server.close();
    }

    @Test
    void endToEndWithFetchedKey() throws Exception {
        HttqClient client = HttqClient.fetchKey(http, base);
        assertArrayEquals(keys.getPublic().getEncoded(), client.serverKey().getEncoded());
        byte[] msg = "ciao HTTQ".getBytes(StandardCharsets.UTF_8);
        assertArrayEquals(msg, client.post("/echo", msg));
        assertArrayEquals(new byte[0], client.post("/echo", new byte[0]));
    }

    @Test
    void plainRequestIsRejected() throws Exception {
        HttpResponse<Void> resp = http.send(HttpRequest.newBuilder(base.resolve("/echo"))
                        .POST(HttpRequest.BodyPublishers.ofString("in chiaro")).build(),
                HttpResponse.BodyHandlers.discarding());
        assertEquals(400, resp.statusCode());
    }

    @Test
    void handlerErrorBecomes500() {
        HttqClient client = HttqClient.withPinnedKey(http, base, keys.getPublic());
        IOException e = assertThrows(IOException.class, () -> client.post("/fail", new byte[] {1}));
        assertEquals("HTTQ: risposta HTTP 500", e.getMessage());
    }

    @Test
    void unknownSubPathIs404() throws Exception {
        HttpResponse<Void> resp = http.send(HttpRequest.newBuilder(base.resolve("/echo/altro"))
                        .POST(HttpRequest.BodyPublishers.ofByteArray(new byte[] {1})).build(),
                HttpResponse.BodyHandlers.discarding());
        assertEquals(404, resp.statusCode());
    }
}
