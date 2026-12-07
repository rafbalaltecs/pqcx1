package it.pqcx1.kem;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Objects;

/**
 * Cifratura ibrida a chiave pubblica post-quantistica (schema KEM-DEM):
 * <ol>
 *   <li>ML-KEM (FIPS 203, implementazione del JDK) produce un segreto condiviso;</li>
 *   <li>HKDF-SHA256 ne deriva una chiave AES-256;</li>
 *   <li>AES-256-GCM cifra e autentica i dati; l'intestazione e l'incapsulamento
 *       ML-KEM sono autenticati come dati associati.</li>
 * </ol>
 * Costruita sopra {@link KemSession} e {@link Aead}. Non usa la costruzione sperimentale
 * PQC-X1: si appoggia solo a primitive standardizzate. Il formato è versionato per
 * permettere in futuro l'aggiunta di altri KEM (crypto-agility).
 *
 * <h2>Formato del messaggio (v1)</h2>
 * <pre>
 *   "PQX1" (4 byte) | versione = 1 (1 byte) | len(enc) (2 byte, big endian)
 *   | enc (incapsulamento ML-KEM) | nonce (12 byte) | ciphertext AES-GCM + tag (16 byte)
 * </pre>
 * Thread-safe: la classe è senza stato.
 */
public final class PqcCipher {

    private static final byte[] MAGIC = {'P', 'Q', 'X', '1'};
    private static final byte VERSION = 1;
    private static final int HEADER_FIXED = MAGIC.length + 1 + 2;
    private static final byte[] HKDF_INFO =
            "it.pqcx1 v1 ML-KEM/HKDF-SHA256/AES-256-GCM".getBytes(StandardCharsets.US_ASCII);

    private PqcCipher() {}

    /** Genera una coppia di chiavi ML-KEM. */
    public static KeyPair generateKeyPair(MlKemLevel level) throws PqcCryptoException {
        Objects.requireNonNull(level, "level");
        try {
            return KeyPairGenerator.getInstance(level.jcaName()).generateKeyPair();
        } catch (GeneralSecurityException e) {
            throw new PqcCryptoException("generazione chiavi non riuscita", e);
        }
    }

    /** Ricostruisce una chiave pubblica da {@link PublicKey#getEncoded()} (X.509). */
    public static PublicKey decodePublicKey(byte[] x509) throws PqcCryptoException {
        try {
            return KeyFactory.getInstance("ML-KEM").generatePublic(new X509EncodedKeySpec(x509));
        } catch (GeneralSecurityException e) {
            throw new PqcCryptoException("chiave pubblica non valida", e);
        }
    }

    /** Ricostruisce una chiave privata da {@link PrivateKey#getEncoded()} (PKCS#8). */
    public static PrivateKey decodePrivateKey(byte[] pkcs8) throws PqcCryptoException {
        try {
            return KeyFactory.getInstance("ML-KEM").generatePrivate(new PKCS8EncodedKeySpec(pkcs8));
        } catch (GeneralSecurityException e) {
            throw new PqcCryptoException("chiave privata non valida", e);
        }
    }

    public static byte[] encrypt(PublicKey recipient, byte[] plaintext) throws PqcCryptoException {
        return encrypt(recipient, plaintext, new byte[0]);
    }

    /**
     * Cifra {@code plaintext} per il titolare di {@code recipient}.
     *
     * @param aad dati associati autenticati ma non cifrati (es. identificativo del contesto);
     *            gli stessi byte vanno passati a {@link #decrypt}
     */
    public static byte[] encrypt(PublicKey recipient, byte[] plaintext, byte[] aad)
            throws PqcCryptoException {
        Objects.requireNonNull(plaintext, "plaintext");
        Objects.requireNonNull(aad, "aad");
        KemSession session = KemSession.encapsulate(recipient);
        byte[] header = header(session.encapsulation());
        byte[] sealed = Aead.seal(session.deriveAesKey(HKDF_INFO), plaintext, header, aad);
        return ByteBuffer.allocate(header.length + sealed.length).put(header).put(sealed).array();
    }

    public static byte[] decrypt(PrivateKey key, byte[] message) throws PqcCryptoException {
        return decrypt(key, message, new byte[0]);
    }

    /**
     * Decifra e verifica un messaggio prodotto da {@link #encrypt}.
     *
     * @throws PqcCryptoException se il messaggio è malformato, manomesso, destinato
     *         a un'altra chiave o se {@code aad} non coincide
     */
    public static byte[] decrypt(PrivateKey key, byte[] message, byte[] aad)
            throws PqcCryptoException {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(aad, "aad");
        if (message.length < HEADER_FIXED
                || !Arrays.equals(message, 0, MAGIC.length, MAGIC, 0, MAGIC.length)) {
            throw new PqcCryptoException("formato non riconosciuto");
        }
        if (message[MAGIC.length] != VERSION) {
            throw new PqcCryptoException("versione non supportata");
        }
        int encLen = Short.toUnsignedInt(ByteBuffer.wrap(message, MAGIC.length + 1, 2).getShort());
        int headerLen = HEADER_FIXED + encLen;
        if (message.length < headerLen + Aead.OVERHEAD) {
            throw new PqcCryptoException("messaggio troncato");
        }
        byte[] enc = Arrays.copyOfRange(message, HEADER_FIXED, headerLen);
        byte[] header = Arrays.copyOf(message, headerLen);
        try {
            KemSession session = KemSession.decapsulate(key, enc);
            return Aead.open(session.deriveAesKey(HKDF_INFO), message, headerLen,
                    message.length - headerLen, header, aad);
        } catch (PqcCryptoException e) {
            // Messaggio unico: non rivelare quale controllo è fallito.
            throw new PqcCryptoException("decifratura non riuscita", e);
        }
    }

    private static byte[] header(byte[] enc) {
        if (enc.length > 0xFFFF) {
            throw new IllegalStateException("incapsulamento troppo lungo");
        }
        return ByteBuffer.allocate(HEADER_FIXED + enc.length)
                .put(MAGIC).put(VERSION).putShort((short) enc.length).put(enc).array();
    }
}
