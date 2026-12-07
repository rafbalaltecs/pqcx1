package it.pqcx1.kem;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.util.Arrays;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;

class KemSessionTest {

    private static final byte[] INFO_A = "scopo A".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] INFO_B = "scopo B".getBytes(StandardCharsets.US_ASCII);

    @Test
    void bothSidesDeriveSameKeys() throws Exception {
        KeyPair kp = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
        KemSession sender = KemSession.encapsulate(kp.getPublic());
        KemSession receiver = KemSession.decapsulate(kp.getPrivate(), sender.encapsulation());
        assertArrayEquals(sender.deriveAesKey(INFO_A).getEncoded(), receiver.deriveAesKey(INFO_A).getEncoded());
        assertArrayEquals(sender.deriveAesKey(INFO_B).getEncoded(), receiver.deriveAesKey(INFO_B).getEncoded());
    }

    @Test
    void differentLabelsGiveIndependentKeys() throws Exception {
        KeyPair kp = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
        KemSession s = KemSession.encapsulate(kp.getPublic());
        SecretKey a = s.deriveAesKey(INFO_A);
        SecretKey b = s.deriveAesKey(INFO_B);
        assertFalse(Arrays.equals(a.getEncoded(), b.getEncoded()));
        assertEquals(32, a.getEncoded().length); // AES-256
    }

    @Test
    void wrongKeyGivesDifferentSecret() throws Exception {
        KeyPair a = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
        KeyPair b = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
        KemSession sender = KemSession.encapsulate(a.getPublic());
        // Rifiuto implicito: nessun errore, ma un segreto diverso.
        KemSession wrong = KemSession.decapsulate(b.getPrivate(), sender.encapsulation());
        assertFalse(Arrays.equals(sender.deriveAesKey(INFO_A).getEncoded(), wrong.deriveAesKey(INFO_A).getEncoded()));
    }

    @Test
    void malformedEncapsulationIsRejected() throws Exception {
        KeyPair kp = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
        assertThrows(PqcCryptoException.class, () -> KemSession.decapsulate(kp.getPrivate(), new byte[10]));
    }

    @Test
    void aeadRoundTripAndAadBinding() throws Exception {
        KeyPair kp = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
        SecretKey k = KemSession.encapsulate(kp.getPublic()).deriveAesKey(INFO_A);
        byte[] msg = "testo".getBytes(StandardCharsets.UTF_8);
        byte[] p1 = {1, 2};
        byte[] p2 = {3};
        byte[] sealed = Aead.seal(k, msg, p1, p2);
        assertArrayEquals(msg, Aead.open(k, sealed, p1, p2));
        assertThrows(PqcCryptoException.class, () -> Aead.open(k, sealed, p1));
        assertThrows(PqcCryptoException.class, () -> Aead.open(k, Arrays.copyOf(sealed, Aead.OVERHEAD - 1)));
        byte[] bad = sealed.clone();
        bad[Aead.NONCE_BYTES] ^= 1;
        assertThrows(PqcCryptoException.class, () -> Aead.open(k, bad, p1, p2));
    }
}
