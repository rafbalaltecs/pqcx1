package it.pqcx1.http;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import it.pqcx1.kem.PqcCipher;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.PrivateKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Properties;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Messaggi prodotti dalla versione 0.1.0 (prima del passaggio a KemSession/Aead) devono
 * restare leggibili: il formato v1 è un contratto pubblico.
 */
class FormatCompatibilityTest {

    private static final Clock VECTOR_CLOCK =
            Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC);
    private static Properties v;
    private static PrivateKey key;

    @BeforeAll
    static void load() throws Exception {
        v = new Properties();
        try (Reader r = Files.newBufferedReader(Path.of("src/test/resources/vectors/format-v1.properties"))) {
            v.load(r);
        }
        key = PqcCipher.decodePrivateKey(hex("private_key"));
    }

    private static byte[] hex(String name) {
        return HexFormat.of().parseHex(v.getProperty(name));
    }

    private static byte[] utf8(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void pqcCipherV1MessageStillDecrypts() throws Exception {
        assertArrayEquals(utf8("vettore di prova v1"),
                PqcCipher.decrypt(key, hex("pqcipher_message"), hex("pqcipher_aad")));
    }

    @Test
    void httqV1RequestStillOpens() throws Exception {
        HttqProtocol.OpenedRequest req = HttqProtocol.openRequest(
                key, "POST", "/api/x", hex("httq_request"), VECTOR_CLOCK, new ReplayCache());
        assertArrayEquals(utf8("richiesta v1"), req.body());
    }

    @Test
    void httqV1ResponseStillOpens() throws Exception {
        assertArrayEquals(utf8("risposta v1"),
                HttqProtocol.openResponseAsServer(key, hex("httq_request"), hex("httq_response")));
    }
}
