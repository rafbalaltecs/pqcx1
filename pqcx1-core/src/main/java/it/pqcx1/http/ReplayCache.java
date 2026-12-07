package it.pqcx1.http;

import java.time.Duration;
import java.util.HexFormat;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Memoria degli incapsulamenti ML-KEM già ricevuti, per rifiutare le richieste ripetute.
 * <p>
 * Una richiesta accettata all'istante t ha un timestamp entro ±{@link HttqProtocol#MAX_CLOCK_SKEW};
 * una sua copia potrebbe superare il controllo temporale fino a t + 2·skew. Le voci vengono
 * quindi conservate per 2·skew e poi eliminate.
 * <p>
 * Funziona su un solo processo: con più istanze del server serve una cache condivisa
 * (es. Redis).
 */
public final class ReplayCache {

    private final ConcurrentHashMap<String, Long> seen = new ConcurrentHashMap<>();
    private final long retentionMillis;

    public ReplayCache() {
        this(HttqProtocol.MAX_CLOCK_SKEW.multipliedBy(2));
    }

    public ReplayCache(Duration retention) {
        this.retentionMillis = retention.toMillis();
    }

    /** Registra l'identificativo e restituisce {@code true} se non era mai stato visto. */
    boolean firstSeen(byte[] id, long nowMillis) {
        seen.values().removeIf(expiry -> expiry < nowMillis);
        return seen.putIfAbsent(HexFormat.of().formatHex(id), nowMillis + retentionMillis) == null;
    }

    int size() {
        return seen.size();
    }
}
