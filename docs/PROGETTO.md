# PQC-X1 — Descrizione del progetto

> Bozza di base per la compilazione dei moduli del bando. I campi tra `[ ]` vanno completati in base ai requisiti del bando.

## 1. Sintesi

PQC-X1 è una libreria Java open source per la cifratura post-quantistica, affiancata da un laboratorio di ricerca su nuove strutture matriciali per problemi su reticoli.

Il progetto ha tre linee:

1. **Linea applicativa.** Una libreria Java senza dipendenze esterne che rende semplice adottare ML-KEM, lo standard NIST FIPS 203 (agosto 2024), nei sistemi esistenti. Offre cifratura ibrida (ML-KEM + AES-256-GCM), un formato dei messaggi versionato e predisposto per cambiare algoritmo (crypto-agility).
2. **HTTQ — comunicazione web post-quantistica end-to-end.** Un livello di cifratura che viaggia dentro HTTPS e protegge il contenuto di richieste e risposte da client ad applicazione, anche nei punti in cui TLS viene interrotto (CDN, bilanciatori, proxy, log). Segue il modello di Oblivious HTTP (RFC 9458) con ML-KEM come incapsulamento. Si adotta senza cambiare browser, infrastruttura o URL.
3. **Linea di ricerca.** Lo studio della costruzione sperimentale PQC-X1, una matrice a blocchi 2r×2r con vincolo `W = X + Y + Z (mod q)`. L'analisi preliminare ha già mostrato che il vincolo rende la distribuzione distinguibile da quella uniforme. L'obiettivo è capire se e come strutture di questo tipo possano ridurre la dimensione delle chiavi senza perdere sicurezza, oppure documentare in modo rigoroso perché non possono.

## 2. Problema e motivazione

- I computer quantistici su larga scala renderebbero insicuri RSA ed ECC (algoritmo di Shor).
- I dati cifrati oggi possono essere conservati e decifrati in futuro ("harvest now, decrypt later").
- Le autorità (NIST, ENISA, ACN) raccomandano di pianificare subito la migrazione verso algoritmi post-quantistici.
- Molte PMI e pubbliche amministrazioni usano Java ma mancano di strumenti semplici e documentati in italiano per la migrazione.

## 3. Obiettivi

| # | Obiettivo | Indicatore di risultato |
|---|---|---|
| O1 | Libreria Java stabile per cifratura post-quantistica | Versione 1.0 pubblicata, copertura test ≥ 90% |
| O2 | Supporto multi-piattaforma | Esempi d'integrazione per [server, Android, CLI] |
| O3 | Schema ibrido classico + post-quantistico | X25519 + ML-KEM implementato e testato |
| O3b | HTTQ pronto per l'integrazione | Spring MVC già disponibile (`@PQCXController`); da fare: Jakarta EE, WebFlux, client Android, rotazione chiavi, almeno un pilota |
| O4 | Analisi scientifica di PQC-X1 | Rapporto tecnico con analisi degli attacchi (primal, dual, BKW, strutturali) |
| O5 | Revisione indipendente | Audit esterno del codice e del formato |

## 4. Stato attuale (TRL)

- Linea applicativa: **TRL 3–4**. Prototipo funzionante in Java 25 con test automatici.
- HTTQ: **TRL 3–4**. Server, client e protocollo funzionanti in laboratorio, con test su integrità, legame richiesta-endpoint e protezione dal replay. Integrazione Spring MVC (`@PQCXController`) validata in un'applicazione Spring Boot reale, sia su Spring Boot 4.2 (Jackson 3) sia su Spring Boot 3.5 (Jackson 2).
- Linea di ricerca: **TRL 1–2**. Proprietà strutturali determinate e verificate sperimentalmente (rango, distinguitore, recupero toy).

## 5. Innovatività

- Architettura a strati: un unico nucleo crittografico (`KemSession` + `Aead`) su cui sono costruiti sia la cifratura dei messaggi sia HTTQ. La revisione di sicurezza si concentra su poche centinaia di righe.
- Libreria senza dipendenze di terze parti, basata sulle implementazioni ML-KEM del JDK 25 LTS: superficie d'attacco ridotta e manutenzione semplice.
- Formato dei messaggi versionato, pensato per la crypto-agility.
- HTTQ porta la protezione post-quantistica oltre il canale TLS, fino all'applicazione, senza richiedere modifiche ai browser o all'infrastruttura di rete.
- Adozione con una sola annotazione: in un'applicazione Spring esistente basta sostituire `@RestController` con `@PQCXController`. Il codice applicativo e la serializzazione JSON (Jackson) non cambiano, quindi il costo di migrazione per lo sviluppatore è minimo.
- Approccio di ricerca trasparente: risultati negativi e limiti sono documentati e riproducibili.

## 6. Piano di lavoro

| WP | Titolo | Durata | Risultati |
|---|---|---|---|
| WP1 | Consolidamento libreria (API, formato, test, documentazione) | [mesi 1–4] | Libreria 0.x, documentazione |
| WP2 | Schema ibrido X25519 + ML-KEM e firma ML-DSA (FIPS 204) | [mesi 3–7] | Moduli aggiuntivi |
| WP2b | HTTQ: rotazione chiavi, cifratura header, integrazioni Spring/Jakarta/Android | [mesi 3–9] | HTTQ 1.0, specifica pubblica |
| WP3 | Ricerca PQC-X1: modello formale, attacchi, confronto con LWE standard | [mesi 1–10] | Rapporto tecnico |
| WP4 | Integrazione e casi pilota | [mesi 6–10] | Esempi, pilota con [partner] |
| WP5 | Audit, rilascio 1.0, diffusione | [mesi 9–12] | Audit, rilascio, pubblicazioni |

## 7. Rischi e mitigazioni

| Rischio | Mitigazione |
|---|---|
| PQC-X1 si rivela insicura | La linea applicativa non dipende da PQC-X1; il risultato negativo viene pubblicato come contributo scientifico |
| Vulnerabilità nell'implementazione | Uso esclusivo di primitive del JDK, test, audit esterno |
| Evoluzione degli standard | Formato versionato e crypto-agility |
| Errori di progettazione nel protocollo HTTQ | Basato su modelli standard (OHTTP, HPKE); specifica pubblica; audit esterno prima della 1.0 |

## 8. Impatto

- Strumento open source per la migrazione post-quantistica di applicazioni Java.
- Documentazione e formazione in italiano.
- [Impatto economico/territoriale richiesto dal bando]

## 9. Team

[Nomi, ruoli, competenze]

## 10. Budget

[Voci di costo: personale, audit esterno, infrastruttura, diffusione]

## 11. Dichiarazione sui limiti

La costruzione PQC-X1 è sperimentale e non è stata dimostrata sicura. Nessuna affermazione di sicurezza viene fatta su di essa. La cifratura offerta dalla libreria si basa esclusivamente su algoritmi standardizzati (FIPS 203).
