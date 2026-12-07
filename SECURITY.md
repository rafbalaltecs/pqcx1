# Sicurezza

## Stato

- `it.pqcx1.kem` usa solo primitive standard del JDK (ML-KEM FIPS 203, HKDF-SHA256, AES-256-GCM). La composizione e il formato dei messaggi non hanno ancora avuto una revisione crittografica indipendente.
- `it.pqcx1.lab` è materiale di ricerca. **Non usarlo per proteggere dati.** Non è a tempo costante e la costruzione PQC-X1 non ha prove di sicurezza.

## Limiti noti

- La sicurezza dipende dall'implementazione ML-KEM del JDK usato: mantenere il JDK aggiornato.
- Nessuna protezione a livello di libreria contro canali laterali oltre quella offerta dal JDK.
- La libreria cifra messaggi singoli in memoria: non gestisce flussi, rotazione chiavi o archiviazione sicura delle chiavi private (usare un keystore o un HSM).
- Nessuna certificazione (FIPS 140-3, Common Criteria) è stata ottenuta.

## Prima di un uso in produzione

1. Revisione indipendente del codice e del formato.
2. Valutare lo schema ibrido classico + post-quantistico (es. X25519 + ML-KEM) se richiesto dal contesto.
3. Usare un modulo crittografico certificato quando le norme lo richiedono.

## Segnalazioni

Segnalare le vulnerabilità in privato al responsabile del progetto, non con issue pubbliche.
