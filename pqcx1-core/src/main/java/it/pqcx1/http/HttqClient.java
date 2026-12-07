package it.pqcx1.http;

import it.pqcx1.kem.PqcCipher;
import it.pqcx1.kem.PqcCryptoException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.PublicKey;
import java.time.Clock;
import java.util.Objects;

/**
 * Client HTTQ basato su {@link java.net.http.HttpClient}.
 * <p>
 * La chiave pubblica del server può essere:
 * <ul>
 *   <li><b>fissata</b> ({@link #withPinnedKey}): distribuita con l'applicazione. È l'opzione
 *       più sicura, perché la protezione non dipende da TLS nemmeno per la chiave;</li>
 *   <li><b>scaricata</b> ({@link #fetchKey}) da {@link HttqProtocol#KEY_PATH}: in questo caso
 *       l'autenticità della chiave si basa su HTTPS, quindi {@code baseUri} deve essere https.</li>
 * </ul>
 */
public final class HttqClient {

    private final HttpClient http;
    private final URI base;
    private final PublicKey serverKey;
    private final Clock clock;

    private HttqClient(HttpClient http, URI base, PublicKey serverKey, Clock clock) {
        this.http = Objects.requireNonNull(http, "http");
        this.base = Objects.requireNonNull(base, "base");
        this.serverKey = Objects.requireNonNull(serverKey, "serverKey");
        this.clock = clock;
    }

    public static HttqClient withPinnedKey(HttpClient http, URI base, PublicKey serverKey) {
        return new HttqClient(http, base, serverKey, Clock.systemUTC());
    }

    public static HttqClient fetchKey(HttpClient http, URI base)
            throws IOException, InterruptedException, PqcCryptoException {
        HttpRequest req = HttpRequest.newBuilder(base.resolve(HttqProtocol.KEY_PATH)).GET().build();
        HttpResponse<byte[]> resp = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
        if (resp.statusCode() != 200) {
            throw new IOException("HTTQ: chiave del server non disponibile (HTTP " + resp.statusCode() + ")");
        }
        return withPinnedKey(http, base, PqcCipher.decodePublicKey(resp.body()));
    }

    public PublicKey serverKey() {
        return serverKey;
    }

    /** Invia {@code body} cifrato a {@code path} e restituisce la risposta decifrata. */
    public byte[] post(String path, byte[] body)
            throws IOException, InterruptedException, PqcCryptoException {
        URI uri = base.resolve(path);
        HttqProtocol.SealedRequest sealed =
                HttqProtocol.sealRequest(serverKey, "POST", HttqProtocol.target(uri), body, clock);
        HttpRequest req = HttpRequest.newBuilder(uri)
                .header("Content-Type", HttqProtocol.REQUEST_CONTENT_TYPE)
                .POST(HttpRequest.BodyPublishers.ofByteArray(sealed.message()))
                .build();
        HttpResponse<byte[]> resp = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
        if (resp.statusCode() != 200) {
            throw new IOException("HTTQ: risposta HTTP " + resp.statusCode());
        }
        return sealed.openResponse(resp.body());
    }
}
