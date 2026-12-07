package it.pqcx1.kem;

import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.util.Objects;
import javax.crypto.KDF;
import javax.crypto.KEM;
import javax.crypto.SecretKey;
import javax.crypto.spec.HKDFParameterSpec;

/**
 * Segreto condiviso ML-KEM fra due parti, da cui si derivano chiavi simmetriche.
 * È il nucleo comune della libreria: {@link PqcCipher} e il protocollo HTTQ sono
 * costruiti sopra questa classe.
 * <pre>
 *   // mittente                                   // destinatario
 *   KemSession s = KemSession.encapsulate(pub);   KemSession s = KemSession.decapsulate(priv, enc);
 *   byte[] enc = s.encapsulation();  ── enc ──▶
 *   SecretKey k = s.deriveAesKey(info);           SecretKey k = s.deriveAesKey(info);   // stessa chiave
 * </pre>
 * Le chiavi derivate con {@code info} diverse sono indipendenti fra loro: una sessione può
 * quindi fornire chiavi separate per scopi diversi (es. richiesta e risposta).
 * <p>
 * Il segreto condiviso non è mai esposto direttamente.
 */
public final class KemSession {

    private static final String KEM_ALGORITHM = "ML-KEM";
    private static final String KDF_ALGORITHM = "HKDF-SHA256";
    private static final int AES_KEY_BYTES = 32;
    private static final SecureRandom RNG = new SecureRandom();

    private final SecretKey shared;
    private final byte[] encapsulation;

    private KemSession(SecretKey shared, byte[] encapsulation) {
        this.shared = shared;
        this.encapsulation = encapsulation;
    }

    /** Lato mittente: crea un nuovo segreto condiviso con il titolare di {@code recipient}. */
    public static KemSession encapsulate(PublicKey recipient) throws PqcCryptoException {
        Objects.requireNonNull(recipient, "recipient");
        try {
            KEM.Encapsulated e = KEM.getInstance(KEM_ALGORITHM).newEncapsulator(recipient, RNG).encapsulate();
            return new KemSession(e.key(), e.encapsulation());
        } catch (GeneralSecurityException e) {
            throw new PqcCryptoException("incapsulamento ML-KEM non riuscito", e);
        }
    }

    /**
     * Lato destinatario: ricava il segreto condiviso da un incapsulamento ricevuto.
     * <p>
     * ML-KEM usa il rifiuto implicito: un incapsulamento alterato o destinato a un'altra
     * chiave non genera errore qui, ma produce un segreto diverso, per cui la successiva
     * verifica autenticata (es. AES-GCM) fallisce.
     */
    public static KemSession decapsulate(PrivateKey key, byte[] encapsulation) throws PqcCryptoException {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(encapsulation, "encapsulation");
        try {
            byte[] enc = encapsulation.clone();
            return new KemSession(KEM.getInstance(KEM_ALGORITHM).newDecapsulator(key).decapsulate(enc), enc);
        } catch (GeneralSecurityException e) {
            throw new PqcCryptoException("decapsulamento ML-KEM non riuscito", e);
        }
    }

    /** Incapsulamento da trasmettere al destinatario. */
    public byte[] encapsulation() {
        return encapsulation.clone();
    }

    /**
     * Deriva una chiave AES-256 con HKDF-SHA256 (estrazione senza sale, espansione con {@code info}).
     *
     * @param info etichetta che identifica lo scopo della chiave; etichette diverse danno chiavi indipendenti
     */
    public SecretKey deriveAesKey(byte[] info) throws PqcCryptoException {
        Objects.requireNonNull(info, "info");
        try {
            return KDF.getInstance(KDF_ALGORITHM).deriveKey("AES",
                    HKDFParameterSpec.ofExtract().addIKM(shared).thenExpand(info, AES_KEY_BYTES));
        } catch (GeneralSecurityException e) {
            throw new PqcCryptoException("derivazione chiave non riuscita", e);
        }
    }
}
