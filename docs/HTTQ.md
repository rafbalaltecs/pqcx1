# HTTQ v1 — cifratura post-quantistica del contenuto HTTP

**Stato: prototipo.** Il protocollo non ha ancora avuto una revisione crittografica indipendente.

## Cos'è (e cosa non è)

HTTQ **non sostituisce HTTPS**: è un livello aggiuntivo che viaggia *dentro* HTTPS.

```
┌──────────────────────────────────────────────┐
│ TLS 1.3 (HTTPS) — idealmente con X25519MLKEM768 │  protegge il canale fino al primo terminatore TLS
│  ┌────────────────────────────────────────┐  │
│  │ HTTQ — ML-KEM-768 + AES-256-GCM         │  │  protegge il contenuto da client a applicazione
│  │  corpo della richiesta / della risposta │  │
│  └────────────────────────────────────────┘  │
└──────────────────────────────────────────────┘
```

TLS viene spesso interrotto prima dell'applicazione: CDN, bilanciatori di carico, WAF, proxy aziendali, sistemi di log. In quei punti il contenuto è in chiaro. Con HTTQ il corpo resta cifrato fino al codice applicativo che possiede la chiave privata ML-KEM.

Il modello è quello di **Oblivious HTTP (RFC 9458)** e **HPKE (RFC 9180)**, con ML-KEM (FIPS 203) come meccanismo d'incapsulamento.

## Costruito sulla libreria

HTTQ non contiene crittografia propria: usa il nucleo del package `it.pqcx1.kem`.

| Passo | Componente della libreria |
|---|---|
| Incapsulamento ML-KEM e derivazione delle chiavi di richiesta e risposta | `KemSession` |
| Cifratura autenticata del corpo | `Aead` (AES-256-GCM) |
| Lettura della chiave pubblica del server | `PqcCipher.decodePublicKey` |

## Come funziona

1. Il server ha una coppia di chiavi ML-KEM-768 e pubblica la chiave pubblica su `GET /.well-known/httq-key` (`Content-Type: application/httq-key`, header `Httq-Key-Id`).
2. Per ogni richiesta il client:
   - incapsula un segreto con la chiave del server → `(enc, ss)`;
   - deriva con HKDF-SHA256 due chiavi AES-256: `k_req` (info `"httq v1 request key"`) e `k_resp` (info `"httq v1 response key"`);
   - cifra `timestamp (u64, ms) || corpo` con AES-256-GCM e `k_req`.
3. Il server decapsula, verifica, controlla timestamp e replay, passa il corpo in chiaro all'applicazione e cifra la risposta con `k_resp`.

## Formati

```
Richiesta  (Content-Type: application/httq-request)
  "HTQ1" | 0x01 | len(enc) u16 BE | enc | nonce (12) | AES-GCM(k_req, ts || corpo) + tag (16)
  AAD = "HTQ1" | 0x01 | len(enc) | enc | metodo | 0x00 | target

Risposta   (Content-Type: application/httq-response)
  "HTR1" | nonce (12) | AES-GCM(k_resp, corpo) + tag (16)
  AAD = "HTR1" | enc
```

`target` = percorso grezzo + eventuale `?query`.

## Proprietà di sicurezza

| Proprietà | Come è ottenuta |
|---|---|
| Riservatezza post-quantistica del corpo | ML-KEM-768 (categoria NIST 3) + AES-256-GCM |
| Integrità e autenticità del corpo | Tag GCM |
| Richiesta legata a metodo ed endpoint | Metodo e target nei dati associati |
| Risposta legata alla sua richiesta | Chiave derivata dal segreto della richiesta, `enc` nei dati associati |
| Protezione dal replay | Finestra temporale ±60 s + cache degli `enc` già visti per 120 s |
| Messaggi d'errore uniformi | Ogni rifiuto restituisce HTTP 400 senza dettagli |

## Limiti noti

- **Metadati visibili**: metodo, percorso, query e header HTTP non sono cifrati (solo autenticati, nel caso di metodo e target). Gli intermediari vedono *dove* va la richiesta, non *cosa* contiene.
- **Nessuna autenticazione del client**: HTTQ autentica il server tramite la sua chiave, non l'utente. L'autenticazione utente resta compito dell'applicazione.
- **Distribuzione della chiave**: con `HttqClient.fetchKey` la chiave del server è affidabile quanto HTTPS. Per la massima sicurezza va fissata nell'applicazione client (`withPinnedKey`).
- **Nessuna forward secrecy** rispetto alla chiave del server: se la chiave privata ML-KEM viene compromessa, il traffico registrato si può decifrare. Mitigazione: rotazione periodica delle chiavi (lavoro futuro).
- **Cache anti-replay locale**: con più istanze del server serve una cache condivisa.
- **Corpo massimo 1 MiB**, cifrato tutto in memoria (niente streaming).
- **Solo POST** nel prototipo.

## Uso

Server (in produzione con `HttpsServer`):

```java
KeyPair keys = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);
HttqServer server = new HttqServer(HttpsServer.create(new InetSocketAddress(8443), 0), keys)
        .handle("/api/pagamenti", body -> elabora(body));
server.start();
```

Client:

```java
HttpClient http = HttpClient.newHttpClient();
HttqClient client = HttqClient.fetchKey(http, URI.create("https://esempio.it"));
byte[] risposta = client.post("/api/pagamenti", richiesta);
```

Demo locale:

```powershell
java -cp pqcx1-core\target\pqcx1-core-0.1.0-SNAPSHOT.jar it.pqcx1.http.HttqDemo
```

## Sviluppi previsti

1. Rotazione delle chiavi con più `Httq-Key-Id` attivi.
2. ~~Integrazione Spring MVC~~ fatta: vedi [SPRING.md](SPRING.md). Restano Jakarta EE (senza Spring), WebFlux e un client Android.
3. Cifratura degli header sensibili (modello Binary HTTP, RFC 9292).
4. Streaming per corpi grandi.
5. Cache anti-replay distribuita.
6. Revisione formale e audit esterno.
