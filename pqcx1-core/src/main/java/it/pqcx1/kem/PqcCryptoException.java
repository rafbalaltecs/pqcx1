package it.pqcx1.kem;

import java.security.GeneralSecurityException;

/** Errore durante un'operazione crittografica della libreria. */
public class PqcCryptoException extends GeneralSecurityException {

    private static final long serialVersionUID = 1L;

    public PqcCryptoException(String message) {
        super(message);
    }

    public PqcCryptoException(String message, Throwable cause) {
        super(message, cause);
    }
}
