package it.pqcx1.lab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class PqcX1Test {

    @Test
    void correlatedMatricesSatisfyConstraint() {
        SplittableRandom rng = new SplittableRandom(1);
        for (int i = 0; i < 50; i++) {
            assertTrue(PqcX1.satisfiesConstraint(PqcX1.correlated(4, 3329, rng)));
        }
    }

    @Test
    void uniformMatricesAlmostNeverSatisfyConstraint() {
        SplittableRandom rng = new SplittableRandom(2);
        for (int i = 0; i < 50; i++) {
            assertFalse(PqcX1.satisfiesConstraint(PqcX1.uniform(4, 3329, rng)));
        }
    }

    @Test
    void rankOfKnownMatrices() {
        long q = 7;
        assertEquals(2, ZqMatrix.of(q, new long[][] {{1, 2}, {3, 4}}).rank());
        assertEquals(1, ZqMatrix.of(q, new long[][] {{1, 2}, {2, 4}}).rank());
        assertEquals(0, ZqMatrix.zeros(3, 3, q).rank());
        // Righe dipendenti solo modulo 7: (1,1) e (8,8) ≡ (1,1)
        assertEquals(1, ZqMatrix.of(q, new long[][] {{1, 1}, {8, 8}}).rank());
    }

    @Test
    void rankRequiresPrimeModulus() {
        assertThrows(IllegalStateException.class,
                () -> ZqMatrix.of(15, new long[][] {{1, 0}, {0, 1}}).rank());
    }

    @Test
    void totalVariationDistance() {
        assertEquals(1.0 - 1.0 / 3.0, PqcX1.totalVariationDistance(3, 1), 1e-12);
        assertEquals(1.0, PqcX1.totalVariationDistance(3329, 8), 0.0);
    }

    @Test
    void toyRecoveryFindsTrueSecret() {
        SplittableRandom rng = new SplittableRandom(20261206);
        for (int i = 0; i < 5; i++) {
            ToyRecovery.Instance inst = ToyRecovery.newInstance(2, 101, rng);
            ToyRecovery.Result res = ToyRecovery.search(inst, Integer.MAX_VALUE);
            assertTrue(res.trueSecretFound());
            assertFalse(res.truncated());
        }
    }
}
