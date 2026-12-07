package it.pqcx1.lab;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Ricerca esaustiva del segreto su istanze toy b = A s + e (mod q),
 * con s ed e a coefficienti in {-1, 0, 1}.
 * <p>
 * Complessità 3^n: serve solo a verificare la meccanica dell'esperimento,
 * non a stimare la sicurezza di parametri realistici.
 */
public final class ToyRecovery {

    /** Limite oltre il quale la ricerca esaustiva viene rifiutata (3^12 ≈ 531k candidati). */
    public static final int MAX_SECRET_DIM = 12;

    public record Instance(ZqMatrix a, long[] secret, long[] error, long[] b) {}

    public record Result(List<long[]> candidates, boolean truncated, boolean trueSecretFound) {}

    private ToyRecovery() {}

    /** Crea un'istanza con A correlata PQC-X1 (2r×2r). */
    public static Instance newInstance(int r, long q, RandomGenerator rng) {
        ZqMatrix a = PqcX1.correlated(r, q, rng);
        long[] s = ternary(a.cols(), rng);
        long[] e = ternary(a.rows(), rng);
        long[] as = a.multiply(s);
        long[] b = new long[as.length];
        for (int i = 0; i < b.length; i++) {
            b[i] = Math.floorMod(as[i] + e[i], q);
        }
        return new Instance(a, s, e, b);
    }

    /**
     * Enumera tutti gli s in {-1,0,1}^n tali che b - A s (mod q) ha tutte le
     * componenti in {-1,0,1}.
     *
     * @param maxCandidates si ferma dopo aver trovato questo numero di candidati
     */
    public static Result search(Instance inst, int maxCandidates) {
        ZqMatrix a = inst.a();
        int n = a.cols();
        if (n > MAX_SECRET_DIM) {
            throw new IllegalArgumentException("n=" + n + " troppo grande per la ricerca esaustiva");
        }
        long q = a.modulus();
        List<long[]> found = new ArrayList<>();
        boolean truecheck = false;
        long[] s = new long[n];
        long total = pow3(n);
        for (long idx = 0; idx < total; idx++) {
            long t = idx;
            for (int j = 0; j < n; j++) {
                s[j] = (t % 3) - 1;
                t /= 3;
            }
            if (isCompatible(a, s, inst.b(), q)) {
                long[] cand = s.clone();
                found.add(cand);
                if (java.util.Arrays.equals(cand, inst.secret())) {
                    truecheck = true;
                }
                if (found.size() >= maxCandidates) {
                    return new Result(found, idx + 1 < total, truecheck);
                }
            }
        }
        return new Result(found, false, truecheck);
    }

    private static boolean isCompatible(ZqMatrix a, long[] s, long[] b, long q) {
        long[] as = a.multiply(s);
        for (int i = 0; i < b.length; i++) {
            long d = Math.floorMod(b[i] - as[i], q);
            if (d != 0 && d != 1 && d != q - 1) {
                return false;
            }
        }
        return true;
    }

    private static long[] ternary(int n, RandomGenerator rng) {
        long[] v = new long[n];
        for (int i = 0; i < n; i++) {
            v[i] = rng.nextInt(3) - 1;
        }
        return v;
    }

    private static long pow3(int n) {
        long p = 1;
        for (int i = 0; i < n; i++) p *= 3;
        return p;
    }
}
