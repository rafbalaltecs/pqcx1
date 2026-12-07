package it.pqcx1.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import it.pqcx1.kem.PqcCryptoException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.security.KeyPair;
import java.time.Clock;
import java.util.Objects;

/**
 * Server HTTQ basato sul server HTTP del JDK. Accetta sia {@code HttpServer} sia
 * {@code HttpsServer}: in produzione usare sempre HTTPS, così HTTQ si aggiunge a TLS
 * invece di sostituirlo.
 * <pre>
 *   HttqServer s = new HttqServer(HttpsServer.create(...), keyPair)
 *       .handle("/api/echo", body -> body);
 *   s.start();
 * </pre>
 * Pubblica automaticamente la chiave pubblica su {@link HttqProtocol#KEY_PATH}.
 */
public final class HttqServer implements AutoCloseable {

    /** Dimensione massima del corpo di una richiesta (1 MiB). */
    public static final int MAX_REQUEST_BYTES = 1 << 20;

    private final HttpServer server;
    private final KeyPair keys;
    private final Clock clock;
    private final ReplayCache replay = new ReplayCache();
    private final byte[] encodedPublicKey;
    private final String keyId;

    public HttqServer(HttpServer server, KeyPair keys) {
        this(server, keys, Clock.systemUTC());
    }

    HttqServer(HttpServer server, KeyPair keys, Clock clock) {
        this.server = Objects.requireNonNull(server, "server");
        this.keys = Objects.requireNonNull(keys, "keys");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.encodedPublicKey = keys.getPublic().getEncoded();
        this.keyId = HttqProtocol.keyId(keys.getPublic());
        server.createContext(HttqProtocol.KEY_PATH, this::serveKey);
    }

    /** Registra un endpoint HTTQ (solo POST) sul percorso esatto {@code path}. */
    public HttqServer handle(String path, HttqHandler handler) {
        Objects.requireNonNull(handler, "handler");
        server.createContext(path, ex -> serve(ex, path, handler));
        return this;
    }

    public void start() {
        server.start();
    }

    public InetSocketAddress address() {
        return server.getAddress();
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private void serveKey(HttpExchange ex) throws IOException {
        try (ex) {
            if (!"GET".equals(ex.getRequestMethod())) {
                ex.sendResponseHeaders(405, -1);
                return;
            }
            ex.getResponseHeaders().set("Content-Type", HttqProtocol.KEY_CONTENT_TYPE);
            ex.getResponseHeaders().set(HttqProtocol.KEY_ID_HEADER, keyId);
            ex.sendResponseHeaders(200, encodedPublicKey.length);
            ex.getResponseBody().write(encodedPublicKey);
        }
    }

    private void serve(HttpExchange ex, String path, HttqHandler handler) throws IOException {
        try (ex) {
            if (!ex.getRequestURI().getRawPath().equals(path)) {
                ex.sendResponseHeaders(404, -1);
                return;
            }
            if (!"POST".equals(ex.getRequestMethod())) {
                ex.sendResponseHeaders(405, -1);
                return;
            }
            byte[] in = ex.getRequestBody().readNBytes(MAX_REQUEST_BYTES + 1);
            if (in.length > MAX_REQUEST_BYTES) {
                ex.sendResponseHeaders(413, -1);
                return;
            }

            HttqProtocol.OpenedRequest req;
            try {
                req = HttqProtocol.openRequest(keys.getPrivate(), ex.getRequestMethod(),
                        HttqProtocol.target(ex.getRequestURI()), in, clock, replay);
            } catch (PqcCryptoException e) {
                // Nessun dettaglio al client sul motivo del rifiuto.
                ex.sendResponseHeaders(400, -1);
                return;
            }

            byte[] sealed;
            try {
                sealed = req.sealResponse(handler.handle(req.body()));
            } catch (Exception e) {
                ex.sendResponseHeaders(500, -1);
                return;
            }
            ex.getResponseHeaders().set("Content-Type", HttqProtocol.RESPONSE_CONTENT_TYPE);
            ex.getResponseHeaders().set("Cache-Control", "no-store");
            ex.sendResponseHeaders(200, sealed.length);
            ex.getResponseBody().write(sealed);
        }
    }
}
