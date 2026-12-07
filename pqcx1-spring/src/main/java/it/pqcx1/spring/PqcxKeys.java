package it.pqcx1.spring;

import it.pqcx1.kem.MlKemLevel;
import it.pqcx1.kem.PqcCipher;
import it.pqcx1.kem.PqcCryptoException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.KeyPair;
import java.util.Objects;

/**
 * Coppia di chiavi ML-KEM del server HTTQ.
 * <pre>
 * &#64;Bean
 * PqcxKeys pqcxKeys() {
 *     return PqcxKeys.loadOrCreate(Path.of("/etc/mia-app/httq"));
 * }
 * </pre>
 * In produzione la chiave privata dovrebbe stare in un keystore, un vault o un HSM:
 * {@link #of(KeyPair)} permette di fornirla da qualunque sorgente.
 */
public final class PqcxKeys {

    public static final String PUBLIC_FILE = "httq-public.der";
    public static final String PRIVATE_FILE = "httq-private.der";

    private final KeyPair keyPair;

    private PqcxKeys(KeyPair keyPair) {
        this.keyPair = Objects.requireNonNull(keyPair, "keyPair");
    }

    public static PqcxKeys of(KeyPair keyPair) {
        return new PqcxKeys(keyPair);
    }

    /** Genera una nuova coppia ML-KEM-768 in memoria. */
    public static PqcxKeys generate() {
        try {
            return new PqcxKeys(PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768));
        } catch (PqcCryptoException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Legge le chiavi da {@code dir} (X.509 / PKCS#8 in DER); se mancano le genera e le salva.
     * Sui sistemi POSIX la chiave privata viene resa leggibile solo dal proprietario.
     */
    public static PqcxKeys loadOrCreate(Path dir) {
        Path pub = dir.resolve(PUBLIC_FILE);
        Path priv = dir.resolve(PRIVATE_FILE);
        try {
            if (Files.exists(pub) && Files.exists(priv)) {
                return new PqcxKeys(new KeyPair(
                        PqcCipher.decodePublicKey(Files.readAllBytes(pub)),
                        PqcCipher.decodePrivateKey(Files.readAllBytes(priv))));
            }
            PqcxKeys keys = generate();
            Files.createDirectories(dir);
            Files.write(priv, keys.keyPair.getPrivate().getEncoded());
            try {
                Files.setPosixFilePermissions(priv, PosixFilePermissions.fromString("rw-------"));
            } catch (UnsupportedOperationException ignored) {
                // Windows: proteggere la cartella con i permessi NTFS.
            }
            Files.write(pub, keys.keyPair.getPublic().getEncoded());
            return keys;
        } catch (IOException e) {
            throw new UncheckedIOException("chiavi HTTQ non leggibili in " + dir, e);
        } catch (PqcCryptoException e) {
            throw new IllegalStateException("chiavi HTTQ non valide in " + dir, e);
        }
    }

    public KeyPair keyPair() {
        return keyPair;
    }
}
