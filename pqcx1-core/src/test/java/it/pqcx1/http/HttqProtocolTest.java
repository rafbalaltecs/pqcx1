package it.pqcx1.http;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import it.pqcx1.kem.MlKemLevel;
import it.pqcx1.kem.PqcCipher;
import it.pqcx1.kem.PqcCryptoException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class HttqProtocolTest {

    private static final byte[] BODY = "{\"conto\":\"IT00\"}".getBytes(StandardCharsets.UTF_8);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC);
    private static KeyPair keys;

    @BeforeAll
    static void keys() throws Exception {
        keys = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
    }

    private static HttqProtocol.SealedRequest seal(String target) throws PqcCryptoException {
        return HttqProtocol.sealRequest(keys.getPublic(), "POST", target, BODY, CLOCK);
    }

    private static HttqProtocol.OpenedRequest open(String target, byte[] msg, Clock clock, ReplayCache rc)
            throws PqcCryptoException {
        return HttqProtocol.openRequest(keys.getPrivate(), "POST", target, msg, clock, rc);
    }

    @Test
    void requestAndResponseRoundTrip() throws Exception {
        HttqProtocol.SealedRequest sealed = seal("/api/x");
        HttqProtocol.OpenedRequest opened = open("/api/x", sealed.message(), CLOCK, new ReplayCache());
        assertArrayEquals(BODY, opened.body());
        byte[] reply = "ok".getBytes(StandardCharsets.UTF_8);
        assertArrayEquals(reply, sealed.openResponse(opened.sealResponse(reply)));
    }

    @Test
    void requestIsBoundToMethodAndPath() throws Exception {
        byte[] msg = seal("/api/x").message();
        assertThrows(PqcCryptoException.class, () -> open("/api/y", msg, CLOCK, new ReplayCache()));
        assertThrows(PqcCryptoException.class, () -> HttqProtocol.openRequest(
                keys.getPrivate(), "PUT", "/api/x", msg, CLOCK, new ReplayCache()));
    }

    @Test
    void tamperingIsDetected() throws Exception {
        byte[] msg = seal("/a").message();
        for (int pos : new int[] {4, 20, msg.length - 1}) {
            byte[] bad = msg.clone();
            bad[pos] ^= 1;
            assertThrows(PqcCryptoException.class, () -> open("/a", bad, CLOCK, new ReplayCache()));
        }
    }

    @Test
    void replayIsRejected() throws Exception {
        byte[] msg = seal("/a").message();
        ReplayCache rc = new ReplayCache();
        open("/a", msg, CLOCK, rc);
        assertThrows(PqcCryptoException.class, () -> open("/a", msg, CLOCK, rc));
        assertEquals(1, rc.size());
    }

    @Test
    void staleRequestIsRejected() throws Exception {
        byte[] msg = seal("/a").message();
        Clock later = Clock.offset(CLOCK, HttqProtocol.MAX_CLOCK_SKEW.plus(Duration.ofSeconds(1)));
        assertThrows(PqcCryptoException.class, () -> open("/a", msg, later, new ReplayCache()));
    }

    @Test
    void responseIsBoundToItsRequest() throws Exception {
        HttqProtocol.SealedRequest first = seal("/a");
        HttqProtocol.SealedRequest second = seal("/a");
        ReplayCache rc = new ReplayCache();
        byte[] replyToFirst = open("/a", first.message(), CLOCK, rc).sealResponse(BODY);
        open("/a", second.message(), CLOCK, rc);
        assertThrows(PqcCryptoException.class, () -> second.openResponse(replyToFirst));
    }

    @Test
    void wrongServerKeyIsRejected() throws Exception {
        KeyPair other = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
        byte[] msg = seal("/a").message();
        assertThrows(PqcCryptoException.class, () -> HttqProtocol.openRequest(
                other.getPrivate(), "POST", "/a", msg, CLOCK, new ReplayCache()));
    }

    @Test
    void targetIncludesQuery() {
        assertEquals("/a/b?x=1", HttqProtocol.target(URI.create("https://h/a/b?x=1")));
        assertEquals("/", HttqProtocol.target(URI.create("https://h")));
    }
}
