package it.pqcx1.lab;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.random.RandomGenerator;

/**
 * Matrice densa a coefficienti in Z_q, con 2 &lt; q &lt; 2^31.
 * Gli elementi sono sempre normalizzati nell'intervallo [0, q).
 * <p>
 * Classe di supporto al laboratorio: non è a tempo costante e non va usata
 * per manipolare materiale segreto reale.
 */
public final class ZqMatrix {

    private final int rows;
    private final int cols;
    private final long q;
    private final long[] data;

    private ZqMatrix(int rows, int cols, long q, long[] data) {
        this.rows = rows;
        this.cols = cols;
        this.q = q;
        this.data = data;
    }

    static void checkModulus(long q) {
        if (q <= 2 || q >= (1L << 31)) {
            throw new IllegalArgumentException("q deve essere in (2, 2^31): " + q);
        }
    }

    /** Vero se q è primo (test probabilistico con probabilità d'errore &lt; 2^-100). */
    public static boolean isPrime(long q) {
        return BigInteger.valueOf(q).isProbablePrime(100);
    }

    public static ZqMatrix zeros(int rows, int cols, long q) {
        checkModulus(q);
        if (rows <= 0 || cols <= 0) {
            throw new IllegalArgumentException("dimensioni non valide");
        }
        return new ZqMatrix(rows, cols, q, new long[rows * cols]);
    }

    public static ZqMatrix uniform(int rows, int cols, long q, RandomGenerator rng) {
        ZqMatrix m = zeros(rows, cols, q);
        for (int i = 0; i < m.data.length; i++) {
            m.data[i] = rng.nextLong(q);
        }
        return m;
    }

    public static ZqMatrix of(long q, long[][] values) {
        ZqMatrix m = zeros(values.length, values[0].length, q);
        for (int i = 0; i < m.rows; i++) {
            if (values[i].length != m.cols) {
                throw new IllegalArgumentException("righe di lunghezza diversa");
            }
            for (int j = 0; j < m.cols; j++) {
                m.set(i, j, values[i][j]);
            }
        }
        return m;
    }

    public int rows() { return rows; }
    public int cols() { return cols; }
    public long modulus() { return q; }

    public long get(int i, int j) {
        return data[i * cols + j];
    }

    void set(int i, int j, long v) {
        data[i * cols + j] = Math.floorMod(v, q);
    }

    public ZqMatrix add(ZqMatrix o) {
        requireSameShape(o);
        long[] r = new long[data.length];
        for (int i = 0; i < r.length; i++) {
            r[i] = (data[i] + o.data[i]) % q;
        }
        return new ZqMatrix(rows, cols, q, r);
    }

    /** Prodotto matrice-vettore mod q; il vettore può contenere valori con segno. */
    public long[] multiply(long[] v) {
        if (v.length != cols) {
            throw new IllegalArgumentException("dimensione vettore errata");
        }
        long[] out = new long[rows];
        for (int i = 0; i < rows; i++) {
            long acc = 0;
            for (int j = 0; j < cols; j++) {
                acc = (acc + get(i, j) * Math.floorMod(v[j], q)) % q;
            }
            out[i] = acc;
        }
        return out;
    }

    /** Estrae il blocco di dimensione h×w con angolo in (r0, c0). */
    public ZqMatrix block(int r0, int c0, int h, int w) {
        ZqMatrix b = zeros(h, w, q);
        for (int i = 0; i < h; i++) {
            System.arraycopy(data, (r0 + i) * cols + c0, b.data, i * w, w);
        }
        return b;
    }

    /** Copia {@code b} a partire dalla posizione (r0, c0). */
    void paste(ZqMatrix b, int r0, int c0) {
        for (int i = 0; i < b.rows; i++) {
            System.arraycopy(b.data, i * b.cols, data, (r0 + i) * cols + c0, b.cols);
        }
    }

    /**
     * Rango su F_q tramite eliminazione di Gauss.
     *
     * @throws IllegalStateException se q non è primo (Z_q non è un campo)
     */
    public int rank() {
        if (!isPrime(q)) {
            throw new IllegalStateException("il rango su F_q richiede q primo, q=" + q);
        }
        long[][] a = new long[rows][cols];
        for (int i = 0; i < rows; i++) {
            System.arraycopy(data, i * cols, a[i], 0, cols);
        }
        int rank = 0;
        for (int c = 0; c < cols && rank < rows; c++) {
            int pivot = -1;
            for (int i = rank; i < rows; i++) {
                if (a[i][c] != 0) { pivot = i; break; }
            }
            if (pivot < 0) continue;
            long[] tmp = a[pivot]; a[pivot] = a[rank]; a[rank] = tmp;
            long inv = modInverse(a[rank][c]);
            for (int j = c; j < cols; j++) {
                a[rank][j] = a[rank][j] * inv % q;
            }
            for (int i = 0; i < rows; i++) {
                if (i == rank || a[i][c] == 0) continue;
                long f = a[i][c];
                for (int j = c; j < cols; j++) {
                    a[i][j] = Math.floorMod(a[i][j] - f * a[rank][j], q);
                }
            }
            rank++;
        }
        return rank;
    }

    private long modInverse(long a) {
        return BigInteger.valueOf(a).modInverse(BigInteger.valueOf(q)).longValueExact();
    }

    private void requireSameShape(ZqMatrix o) {
        if (rows != o.rows || cols != o.cols || q != o.q) {
            throw new IllegalArgumentException("matrici incompatibili");
        }
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ZqMatrix m && rows == m.rows && cols == m.cols && q == m.q
                && Arrays.equals(data, m.data);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(data) + Long.hashCode(q);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < rows; i++) {
            sb.append(Arrays.toString(Arrays.copyOfRange(data, i * cols, (i + 1) * cols))).append('\n');
        }
        return sb.toString();
    }
}
