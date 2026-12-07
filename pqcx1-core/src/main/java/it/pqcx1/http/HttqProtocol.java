package it.pqcx1.http;

import it.pqcx1.kem.Aead;
import it.pqcx1.kem.KemSession;
import it.pqcx1.kem.PqcCryptoException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Objects;
import javax.crypto.SecretKey;

/**
 * HTTQ v1: cifratura post-quantistica end-to-end del contenuto di richieste e risposte
 * HTTP, trasportata dentro HTTPS. Il modello è quello di Oblivious HTTP (RFC 9458).
 * <p>
 * Tutta la crittografia passa dal package {@code it.pqcx1.kem}:
 * <ol>
 *   <li>{@link KemSession}: il client incapsula un segreto con la chiave pubblica ML-KEM
 *       del server e ne deriva due chiavi AES-256 indipendenti, una per la richiesta e
 *       una per la risposta;</li>
 *   <li>{@link Aead}: il corpo viaggia cifrato con AES-256-GCM. Metodo e percorso sono
 *       autenticati (non cifrati): una richiesta non può essere spostata su un altro endpoint;</li>
 *   <li>il server rifiuta richieste fuori dalla finestra temporale o già viste (anti-replay).</li>
 * </ol>
 *
 * <h2>Formati</h2>
 * <pre>
 * Richiesta:  "HTQ1" | ver=1 | len(enc) u16 | enc | nonce(12) | AES-GCM(k_req, ts u64 || corpo)
 *             AAD = intestazione || metodo || 0x00 || target
 * Risposta:   "HTR1" | nonce(12) | AES-GCM(k_resp, corpo)
 *             AAD = "HTR1" || enc
 * </pre>
 */
public final class HttqProtocol {

    /** Percorso dove il server pubblica la propria chiave pubblica ML-KEM (X.509). */
    public static final String KEY_PATH = "/.well-known/httq-key";
    public static final String KEY_CONTENT_TYPE = "application/httq-key";
    public static final String REQUEST_CONTENT_TYPE = "application/httq-request";
    public static final String RESPONSE_CONTENT_TYPE = "application/httq-response";
    public static final String KEY_ID_HEADER = "Httq-Key-Id";

    /** Scarto massimo ammesso fra l'orologio del client e quello del server. */
    public static final Duration MAX_CLOCK_SKEW = Duration.ofSeconds(60);

    private static final byte[] REQ_MAGIC = ascii("HTQ1");
    private static final byte[] RESP_MAGIC = ascii("HTR1");
    private static final byte VERSION = 1;
    private static final int HEADER_FIXED = REQ_MAGIC.length + 1 + 2;
    private static final int TS_BYTES = Long.BYTES;
    private static final byte[] INFO_REQ = ascii("httq v1 request key");
    private static final byte[] INFO_RESP = ascii("httq v1 response key");

    private HttqProtocol() {}

    /** Target canonico (percorso grezzo + query) autenticato nella richiesta. */
    public static String target(URI uri) {
        String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
        return uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery();
    }

    /** Identificativo breve della chiave pubblica: primi 8 byte di SHA-256, in esadecimale. */
    public static String keyId(PublicKey key) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(key.getEncoded());
            return HexFormat.of().formatHex(h, 0, 8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------ client

    /** Richiesta cifrata, con la chiave necessaria per aprire la relativa risposta. */
    public static final class SealedRequest {
        private final byte[] message;
        private final SecretKey responseKey;
        private final byte[] enc;

        private SealedRequest(byte[] message, SecretKey responseKey, byte[] enc) {
            this.message = message;
            this.responseKey = responseKey;
            this.enc = enc;
        }

        /** Byte da inviare come corpo della richiesta HTTP. */
        public byte[] message() {
            return message.clone();
        }

        /** Verifica e decifra la risposta del server a questa richiesta. */
        public byte[] openResponse(byte[] response) throws PqcCryptoException {
            return openResponseWith(responseKey, enc, response);
        }
    }

    public static SealedRequest sealRequest(PublicKey serverKey, String method, String target,
                                            byte[] body, Clock clock) throws PqcCryptoException {
        Objects.requireNonNull(body, "body");
        KemSession session = KemSession.encapsulate(serverKey);
        byte[] enc = session.encapsulation();
        byte[] header = requestHeader(enc);
        byte[] inner = ByteBuffer.allocate(TS_BYTES + body.length).putLong(clock.millis()).put(body).array();
        byte[] sealed = Aead.seal(session.deriveAesKey(INFO_REQ), inner, header, binding(method, target));
        byte[] msg = ByteBuffer.allocate(header.length + sealed.length).put(header).put(sealed).array();
        return new SealedRequest(msg, session.deriveAesKey(INFO_RESP), enc);
    }

    // ------------------------------------------------------------------ server

    /** Richiesta decifrata lato server. */
    public static final class OpenedRequest {
        private final byte[] body;
        private final SecretKey responseKey;
        private final byte[] enc;

        private OpenedRequest(byte[] body, SecretKey responseKey, byte[] enc) {
            this.body = body;
            this.responseKey = responseKey;
            this.enc = enc;
        }

        public byte[] body() {
            return body.clone();
        }

        /** Cifra la risposta per il client che ha inviato questa richiesta. */
        public byte[] sealResponse(byte[] responseBody) throws PqcCryptoException {
            byte[] sealed = Aead.seal(responseKey, responseBody, RESP_MAGIC, enc);
            return ByteBuffer.allocate(RESP_MAGIC.length + sealed.length).put(RESP_MAGIC).put(sealed).array();
        }
    }

    /**
     * Verifica e decifra una richiesta HTTQ.
     *
     * @throws PqcCryptoException se la richiesta è malformata, manomessa, destinata a un
     *         altro metodo/percorso, fuori finestra temporale o già ricevuta
     */
    public static OpenedRequest openRequest(PrivateKey serverKey, String method, String target,
                                            byte[] message, Clock clock, ReplayCache replay)
            throws PqcCryptoException {
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(replay, "replay");
        if (message.length < HEADER_FIXED
                || !Arrays.equals(message, 0, REQ_MAGIC.length, REQ_MAGIC, 0, REQ_MAGIC.length)) {
            throw new PqcCryptoException("richiesta HTTQ malformata");
        }
        if (message[REQ_MAGIC.length] != VERSION) {
            throw new PqcCryptoException("versione HTTQ non supportata");
        }
        int encLen = Short.toUnsignedInt(ByteBuffer.wrap(message, REQ_MAGIC.length + 1, 2).getShort());
        int headerLen = HEADER_FIXED + encLen;
        if (message.length < headerLen + Aead.OVERHEAD + TS_BYTES) {
            throw new PqcCryptoException("richiesta HTTQ troncata");
        }
        byte[] enc = Arrays.copyOfRange(message, HEADER_FIXED, headerLen);
        byte[] header = Arrays.copyOf(message, headerLen);

        KemSession session = KemSession.decapsulate(serverKey, enc);
        byte[] inner = Aead.open(session.deriveAesKey(INFO_REQ), message, headerLen,
                message.length - headerLen, header, binding(method, target));

        long now = clock.millis();
        long ts = ByteBuffer.wrap(inner, 0, TS_BYTES).getLong();
        if (Math.abs(now - ts) > MAX_CLOCK_SKEW.toMillis()) {
            throw new PqcCryptoException("richiesta HTTQ fuori finestra temporale");
        }
        // Il controllo anti-replay avviene dopo l'autenticazione: richieste false non
        // possono riempire la cache.
        if (!replay.firstSeen(enc, now)) {
            throw new PqcCryptoException("richiesta HTTQ ripetuta (replay)");
        }
        return new OpenedRequest(Arrays.copyOfRange(inner, TS_BYTES, inner.length),
                session.deriveAesKey(INFO_RESP), enc);
    }

    /**
     * Apre una risposta conoscendo la chiave privata del server e la richiesta originale.
     * Serve per verifiche e test di interoperabilità; i client normali usano
     * {@link SealedRequest#openResponse}.
     */
    static byte[] openResponseAsServer(PrivateKey serverKey, byte[] request, byte[] response)
            throws PqcCryptoException {
        int encLen = Short.toUnsignedInt(ByteBuffer.wrap(request, REQ_MAGIC.length + 1, 2).getShort());
        byte[] enc = Arrays.copyOfRange(request, HEADER_FIXED, HEADER_FIXED + encLen);
        return openResponseWith(KemSession.decapsulate(serverKey, enc).deriveAesKey(INFO_RESP), enc, response);
    }

    // ------------------------------------------------------------------ interni

    private static byte[] openResponseWith(SecretKey key, byte[] enc, byte[] response)
            throws PqcCryptoException {
        Objects.requireNonNull(response, "response");
        if (response.length < RESP_MAGIC.length + Aead.OVERHEAD
                || !Arrays.equals(response, 0, RESP_MAGIC.length, RESP_MAGIC, 0, RESP_MAGIC.length)) {
            throw new PqcCryptoException("risposta HTTQ malformata");
        }
        return Aead.open(key, response, RESP_MAGIC.length, response.length - RESP_MAGIC.length,
                RESP_MAGIC, enc);
    }

    private static byte[] requestHeader(byte[] enc) {
        return ByteBuffer.allocate(HEADER_FIXED + enc.length)
                .put(REQ_MAGIC).put(VERSION).putShort((short) enc.length).put(enc).array();
    }

    private static byte[] binding(String method, String target) {
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(target, "target");
        byte[] m = method.getBytes(StandardCharsets.US_ASCII);
        byte[] t = target.getBytes(StandardCharsets.UTF_8);
        return ByteBuffer.allocate(m.length + 1 + t.length).put(m).put((byte) 0).put(t).array();
    }

    private static byte[] ascii(String s) {
        return s.getBytes(StandardCharsets.US_ASCII);
    }
}
