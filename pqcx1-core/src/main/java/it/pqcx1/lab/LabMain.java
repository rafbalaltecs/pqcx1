package it.pqcx1.lab;

import java.util.Arrays;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.TreeMap;

/**
 * Esecuzione riproducibile del laboratorio PQC-X1.
 * <pre>
 *   java -jar pqcx1.jar [--seed N] [--q PRIMO] [--r N] [--trials N]
 * </pre>
 * Nota: il generatore pseudo-casuale è diverso da quello del prototipo Python,
 * quindi i singoli numeri possono differire a parità di seed.
 */
public final class LabMain {

    private LabMain() {}

    public static void main(String[] args) {
        long seed = 20261206L;
        long q = 3329;
        int r = 8;
        int trials = 300;
        for (int i = 0; i < args.length; i++) {
            String v = i + 1 < args.length ? args[i + 1] : null;
            switch (args[i]) {
                case "--seed" -> { seed = Long.parseLong(require(v, "--seed")); i++; }
                case "--q" -> { q = Long.parseLong(require(v, "--q")); i++; }
                case "--r" -> { r = Integer.parseInt(require(v, "--r")); i++; }
                case "--trials" -> { trials = Integer.parseInt(require(v, "--trials")); i++; }
                default -> throw new IllegalArgumentException("argomento sconosciuto: " + args[i]);
            }
        }
        if (!ZqMatrix.isPrime(q)) {
            throw new IllegalArgumentException("q deve essere primo: " + q);
        }
        if (r <= 0 || trials <= 0) {
            throw new IllegalArgumentException("r e trials devono essere positivi");
        }

        System.out.println("PQC-X1 laboratorio - PROTOTIPO DI RICERCA, NON SICURO");
        System.out.printf("seed=%d, q=%d, r=%d, dimensione=%dx%d, prove=%d%n%n",
                seed, q, r, 2 * r, 2 * r, trials);

        SplittableRandom rng = new SplittableRandom(seed);
        Map<Integer, Integer> rankC = new TreeMap<>();
        Map<Integer, Integer> rankU = new TreeMap<>();
        int fullC = 0, fullU = 0, accC = 0, accU = 0;
        for (int t = 0; t < trials; t++) {
            ZqMatrix c = PqcX1.correlated(r, q, rng);
            ZqMatrix u = PqcX1.uniform(r, q, rng);
            int rc = c.rank();
            int ru = u.rank();
            rankC.merge(rc, 1, Integer::sum);
            rankU.merge(ru, 1, Integer::sum);
            if (rc == 2 * r) fullC++;
            if (ru == 2 * r) fullU++;
            if (PqcX1.satisfiesConstraint(c)) accC++;
            if (PqcX1.satisfiesConstraint(u)) accU++;
        }
        System.out.printf("Frequenza rango pieno, correlate:   %.3f%n", (double) fullC / trials);
        System.out.printf("Frequenza rango pieno, uniformi:    %.3f%n", (double) fullU / trials);
        System.out.printf("Distinguitore, accettazione corr.:  %.3f%n", (double) accC / trials);
        System.out.printf("Distinguitore, accettazione unif.:  %.3f%n", (double) accU / trials);
        System.out.println("Istogramma ranghi, correlate: " + rankC);
        System.out.println("Istogramma ranghi, uniformi:  " + rankU);
        System.out.printf("Distanza statistica teorica 1 - q^(-r^2): %.17g%n%n",
                PqcX1.totalVariationDistance(q, r));

        long toyQ = 101;
        ToyRecovery.Instance inst = ToyRecovery.newInstance(2, toyQ, rng);
        ToyRecovery.Result res = ToyRecovery.search(inst, (int) toyQ);
        System.out.println("Istanza toy di recupero: 4x4, q=" + toyQ + ", s,e in {-1,0,1}");
        System.out.println("  segreto vero: " + Arrays.toString(inst.secret()));
        System.out.println("  segreto vero fra i candidati: " + res.trueSecretFound());
        System.out.println("  candidati trovati (max " + toyQ + "): " + res.candidates().size()
                + (res.truncated() ? " (troncato)" : ""));
    }

    private static String require(String v, String name) {
        if (v == null) throw new IllegalArgumentException("valore mancante per " + name);
        return v;
    }
}
