package it.pqcx1.kem;

/**
 * Set di parametri ML-KEM standardizzati in FIPS 203.
 */
public enum MlKemLevel {
    /** Categoria di sicurezza NIST 1. */
    ML_KEM_512("ML-KEM-512"),
    /** Categoria di sicurezza NIST 3. Scelta predefinita consigliata. */
    ML_KEM_768("ML-KEM-768"),
    /** Categoria di sicurezza NIST 5. */
    ML_KEM_1024("ML-KEM-1024");

    private final String jcaName;

    MlKemLevel(String jcaName) {
        this.jcaName = jcaName;
    }

    /** Nome dell'algoritmo nel Java Cryptography Architecture. */
    public String jcaName() {
        return jcaName;
    }
}
