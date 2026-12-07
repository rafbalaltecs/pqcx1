package it.pqcx1.kem;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class PqcCipherTest {

    private static final byte[] MSG = "dati riservati".getBytes(StandardCharsets.UTF_8);

    @ParameterizedTest
    @EnumSource(MlKemLevel.class)
    void roundTrip(MlKemLevel level) throws Exception {
        KeyPair kp = PqcCipher.generateKeyPair(level);
        byte[] ct = PqcCipher.encrypt(kp.getPublic(), MSG);
        assertArrayEquals(MSG, PqcCipher.decrypt(kp.getPrivate(), ct));
    }

    @Test
    void emptyPlaintext() throws Exception {
        KeyPair kp = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
        byte[] ct = PqcCipher.encrypt(kp.getPublic(), new byte[0]);
        assertArrayEquals(new byte[0], PqcCipher.decrypt(kp.getPrivate(), ct));
    }

    @Test
    void encodedKeysRoundTrip() throws Exception {
        KeyPair kp = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
        PublicKey pub = PqcCipher.decodePublicKey(kp.getPublic().getEncoded());
        PrivateKey priv = PqcCipher.decodePrivateKey(kp.getPrivate().getEncoded());
        assertArrayEquals(MSG, PqcCipher.decrypt(priv, PqcCipher.encrypt(pub, MSG)));
    }

    @Test
    void tamperedCiphertextIsRejected() throws Exception {
        KeyPair kp = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
        byte[] ct = PqcCipher.encrypt(kp.getPublic(), MSG);
        for (int pos : new int[] {10, ct.length / 2, ct.length - 1}) {
            byte[] bad = ct.clone();
            bad[pos] ^= 1;
            assertThrows(PqcCryptoException.class, () -> PqcCipher.decrypt(kp.getPrivate(), bad));
        }
    }

    @Test
    void wrongKeyIsRejected() throws Exception {
        KeyPair a = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
        KeyPair b = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
        byte[] ct = PqcCipher.encrypt(a.getPublic(), MSG);
        assertThrows(PqcCryptoException.class, () -> PqcCipher.decrypt(b.getPrivate(), ct));
    }

    @Test
    void aadMustMatch() throws Exception {
        KeyPair kp = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
        byte[] aad = "contesto-A".getBytes(StandardCharsets.UTF_8);
        byte[] ct = PqcCipher.encrypt(kp.getPublic(), MSG, aad);
        assertArrayEquals(MSG, PqcCipher.decrypt(kp.getPrivate(), ct, aad));
        assertThrows(PqcCryptoException.class, () -> PqcCipher.decrypt(
                kp.getPrivate(), ct, "contesto-B".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void truncatedOrGarbageIsRejected() throws Exception {
        KeyPair kp = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
        byte[] ct = PqcCipher.encrypt(kp.getPublic(), MSG);
        assertThrows(PqcCryptoException.class,
                () -> PqcCipher.decrypt(kp.getPrivate(), java.util.Arrays.copyOf(ct, 20)));
        assertThrows(PqcCryptoException.class,
                () -> PqcCipher.decrypt(kp.getPrivate(), new byte[] {1, 2, 3}));
    }
}
