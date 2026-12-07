package it.pqcx1.kem;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Objects;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Cifratura autenticata AES-256-GCM con nonce casuale da 96 bit.
 * <p>
 * Formato prodotto da {@link #seal}: {@code nonce (12 byte) | ciphertext | tag (16 byte)}.
 * I dati associati ({@code aad}) sono autenticati ma non cifrati; possono essere passati
 * in più parti, che vengono concatenate nell'ordine dato.
 * <p>
 * Con nonce casuali una stessa chiave non deve cifrare più di circa 2^32 messaggi.
 * Nella libreria ogni chiave deriva da un nuovo incapsulamento ML-KEM e cifra un solo
 * messaggio, quindi il limite non è mai vicino.
 */
public final class Aead {

    public static final int NONCE_BYTES = 12;
    public static final int TAG_BYTES = 16;
    /** Byte aggiunti da {@link #seal} rispetto al testo in chiaro. */
    public static final int OVERHEAD = NONCE_BYTES + TAG_BYTES;

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final SecureRandom RNG = new SecureRandom();

    private Aead() {}

    public static byte[] seal(SecretKey key, byte[] plaintext, byte[]... aad) throws PqcCryptoException {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(plaintext, "plaintext");
        try {
            byte[] nonce = new byte[NONCE_BYTES];
            RNG.nextBytes(nonce);
            byte[] out = new byte[NONCE_BYTES + plaintext.length + TAG_BYTES];
            System.arraycopy(nonce, 0, out, 0, NONCE_BYTES);
            Cipher aes = Cipher.getInstance(TRANSFORMATION);
            aes.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BYTES * 8, nonce));
            for (byte[] part : aad) {
                aes.updateAAD(part);
            }
            aes.doFinal(plaintext, 0, plaintext.length, out, NONCE_BYTES);
            return out;
        } catch (GeneralSecurityException e) {
            throw new PqcCryptoException("cifratura non riuscita", e);
        }
    }

    public static byte[] open(SecretKey key, byte[] sealed, byte[]... aad) throws PqcCryptoException {
        return open(key, sealed, 0, sealed.length, aad);
    }

    /** Verifica e decifra {@code sealed[offset .. offset+length)}. */
    public static byte[] open(SecretKey key, byte[] sealed, int offset, int length, byte[]... aad)
            throws PqcCryptoException {
        Objects.requireNonNull(key, "key");
        Objects.checkFromIndexSize(offset, length, sealed.length);
        if (length < OVERHEAD) {
            throw new PqcCryptoException("dati cifrati troppo corti");
        }
        try {
            Cipher aes = Cipher.getInstance(TRANSFORMATION);
            aes.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BYTES * 8, sealed, offset, NONCE_BYTES));
            for (byte[] part : aad) {
                aes.updateAAD(part);
            }
            return aes.doFinal(sealed, offset + NONCE_BYTES, length - NONCE_BYTES);
        } catch (GeneralSecurityException e) {
            throw new PqcCryptoException("dati cifrati non autentici", e);
        }
    }
}
