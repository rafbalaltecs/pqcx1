package it.pqcx1.lab;

import java.util.random.RandomGenerator;

/**
 * Costruzione sperimentale PQC-X1 (laboratorio V2.3).
 * <pre>
 *   A_c = | X  Y |      W = X + Y + Z  (mod q)
 *         | Z  W |
 * </pre>
 * con X, Y, Z matrici r×r uniformi, quindi A_c è 2r×2r.
 * <p>
 * <b>ATTENZIONE: costruzione di ricerca, NON sicura.</b> Il vincolo fra i blocchi è
 * pubblico e rende A_c distinguibile da una matrice uniforme (vedi
 * {@link #satisfiesConstraint(ZqMatrix)}). Non esiste alcuna riduzione di sicurezza a LWE.
 */
public final class PqcX1 {

    private PqcX1() {}

    /** Genera una matrice correlata A_c di dimensione 2r×2r. */
    public static ZqMatrix correlated(int r, long q, RandomGenerator rng) {
        ZqMatrix x = ZqMatrix.uniform(r, r, q, rng);
        ZqMatrix y = ZqMatrix.uniform(r, r, q, rng);
        ZqMatrix z = ZqMatrix.uniform(r, r, q, rng);
        ZqMatrix w = x.add(y).add(z);
        ZqMatrix a = ZqMatrix.zeros(2 * r, 2 * r, q);
        a.paste(x, 0, 0);
        a.paste(y, 0, r);
        a.paste(z, r, 0);
        a.paste(w, r, r);
        return a;
    }

    /** Genera una matrice uniforme 2r×2r, per confronto. */
    public static ZqMatrix uniform(int r, long q, RandomGenerator rng) {
        return ZqMatrix.uniform(2 * r, 2 * r, q, rng);
    }

    /**
     * Distinguitore strutturale pubblico: verifica W = X + Y + Z (mod q).
     * Accetta sempre le matrici correlate; accetta una matrice uniforme con
     * probabilità q^(-r²).
     */
    public static boolean satisfiesConstraint(ZqMatrix a) {
        if (a.rows() != a.cols() || a.rows() % 2 != 0) {
            return false;
        }
        int r = a.rows() / 2;
        ZqMatrix x = a.block(0, 0, r, r);
        ZqMatrix y = a.block(0, r, r, r);
        ZqMatrix z = a.block(r, 0, r, r);
        ZqMatrix w = a.block(r, r, r, r);
        return w.equals(x.add(y).add(z));
    }

    /**
     * Distanza statistica totale fra la distribuzione vincolata e quella uniforme
     * sulle quadruple di blocchi: 1 - q^(-r²).
     */
    public static double totalVariationDistance(long q, int r) {
        // q^(-r²) = exp(-r² ln q); per parametri realistici è indistinguibile da 0.
        return -Math.expm1(-(double) r * r * Math.log(q));
    }
}
