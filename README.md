# PQC-X1 — libreria Java post-quantistica

<p align="center">
  <img src="docs/img/schiaffo-quantistico.svg" width="820"
       alt="Un guanto ML-KEM dà uno schiaffo a un lucchetto RSA, mentre un lucchetto ECC vola via">
</p>

> Un computer quantistico sufficientemente grande, con l'algoritmo di Shor, romperebbe RSA ed ECC.
> PQC-X1 usa **ML-KEM** (FIPS 203), lo standard NIST progettato per resistere anche a questo.

Libreria Java 25 in più moduli Maven:

| Modulo | Contenuto |
|---|---|
| `pqcx1-core` | Cifratura, HTTQ e laboratorio. Nessuna dipendenza esterna. |
| `pqcx1-spring` | Integrazione Spring MVC: `@EnablePQCX`, `@PQCXController`, `@PqcxEncrypted`, client `RestClient`. Spring Boot 3.5 e 4.x, Jackson 2 e 3. Vedi [docs/SPRING.md](docs/SPRING.md). |
| `examples/pqcx1-spring-demo` | Applicazione Spring Boot d'esempio con un `@PQCXController`. |

Package di `pqcx1-core`, nettamente separati:

| Package | Stato | Cosa fa |
|---|---|---|
| `it.pqcx1.kem` | **Uso applicativo** (da sottoporre comunque a revisione) | Cifratura ibrida a chiave pubblica: ML-KEM (FIPS 203) + HKDF-SHA256 + AES-256-GCM, con le implementazioni del JDK. |
| `it.pqcx1.http` | **Prototipo** | HTTQ: cifratura post-quantistica end-to-end del corpo di richieste e risposte HTTP, sopra HTTPS. Vedi [docs/HTTQ.md](docs/HTTQ.md). |
| `it.pqcx1.lab` | **Ricerca, NON sicuro** | Porting in Java del laboratorio PQC-X1 V2.3: matrici a blocchi correlate, rango su F_q, distinguitore strutturale, recupero toy del segreto. |

La costruzione PQC-X1 non protegge i dati: il vincolo `W = X + Y + Z` è pubblico e rende la matrice distinguibile da una uniforme (vedi [docs/ricerca/PQC-X1-laboratorio-V2.3.md](docs/ricerca/PQC-X1-laboratorio-V2.3.md)). Per questo la cifratura reale usa solo primitive standardizzate. PQC-X1 resta un oggetto di studio.

## Architettura

```
 pqcx1-spring    @PQCXController · PqcxFilter · PqcxRestClient (Spring MVC + Jackson)
       │
       ▼
 it.pqcx1.http   HttqServer · HttqClient · HttqProtocol      (HTTQ, sopra HTTPS)
       │
       ▼
 it.pqcx1.kem    PqcCipher                                    (cifratura di messaggi)
       │
       ▼
                 KemSession  ── ML-KEM + HKDF-SHA256           nucleo crittografico:
                 Aead        ── AES-256-GCM                    unico punto che usa le
       │                                                       primitive del JDK
       ▼
 JDK 25          javax.crypto.KEM · KDF · Cipher
```

Tutta la crittografia passa da `KemSession` e `Aead`: è l'unica parte da sottoporre a revisione per le primitive. `it.pqcx1.lab` è separato e non viene usato dalle altre parti.

## Installazione

Pubblicata su GitHub Packages (licenza Apache 2.0):

```xml
<dependency>
    <groupId>io.github.rafbalaltecs</groupId>
    <artifactId>pqcx1-spring</artifactId>   <!-- oppure pqcx1-core senza Spring -->
    <version>0.1.0</version>
</dependency>
```

Configurazione del repository e del token: [docs/PUBBLICAZIONE.md](docs/PUBBLICAZIONE.md).

## Requisiti

- JDK 25 (LTS) o successivo: include ML-KEM (JEP 496) e l'API HKDF (JEP 510).
- Maven 3.9+.

## Compilazione e test

```powershell
mvn verify
```

## Uso della cifratura

```java
import it.pqcx1.kem.*;
import java.security.KeyPair;

KeyPair kp = PqcCipher.generateKeyPair(MlKemLevel.ML_KEM_768);

byte[] msg = PqcCipher.encrypt(kp.getPublic(), "ciao".getBytes());
byte[] plain = PqcCipher.decrypt(kp.getPrivate(), msg);

// Chiavi serializzabili: X.509 per la pubblica, PKCS#8 per la privata
byte[] pubBytes = kp.getPublic().getEncoded();
var pub = PqcCipher.decodePublicKey(pubBytes);
```

Formato del messaggio (v1): `"PQX1" | versione | len(enc) | enc ML-KEM | nonce 12 B | ciphertext + tag GCM`. L'intestazione e i dati associati opzionali (`aad`) sono autenticati. La compatibilità del formato è verificata da test con messaggi di riferimento in `pqcx1-core/src/test/resources/vectors/`.

Per costruire protocolli propri si può usare direttamente il nucleo:

```java
KemSession s = KemSession.encapsulate(publicKey);      // mittente
byte[] enc = s.encapsulation();                         // da inviare
byte[] c = Aead.seal(s.deriveAesKey("mio-scopo".getBytes()), dati);

KemSession r = KemSession.decapsulate(privateKey, enc); // destinatario
byte[] p = Aead.open(r.deriveAesKey("mio-scopo".getBytes()), c);
```

## HTTQ: contenuto HTTP cifrato con ML-KEM

```java
HttqServer server = new HttqServer(HttpsServer.create(new InetSocketAddress(8443), 0), keys)
        .handle("/api/dati", body -> elabora(body));
server.start();

HttqClient client = HttqClient.fetchKey(HttpClient.newHttpClient(), URI.create("https://esempio.it"));
byte[] risposta = client.post("/api/dati", richiesta);
```

Demo locale:

```powershell
java -cp pqcx1-core\target\pqcx1-core-0.1.0-SNAPSHOT.jar it.pqcx1.http.HttqDemo
```

Specifica, proprietà di sicurezza e limiti: [docs/HTTQ.md](docs/HTTQ.md).

## Spring: `@PQCXController`

```java
@SpringBootApplication
@EnablePQCX
public class Applicazione { ... }

@PQCXController                       // @RestController con tutti gli endpoint cifrati HTTQ
@RequestMapping("/api/pagamenti")
public class PagamentiController {
    @PostMapping
    public EsitoPagamento crea(@RequestBody RichiestaPagamento r) { ... }   // Jackson come sempre
}
```

Guida completa, compatibilità e limiti: [docs/SPRING.md](docs/SPRING.md).

## Esecuzione del laboratorio

```powershell
mvn -q package -DskipTests
java -jar pqcx1-core\target\pqcx1-core-0.1.0-SNAPSHOT.jar --seed 20261206 --q 3329 --r 8 --trials 300
```

Il generatore pseudo-casuale è diverso da quello del prototipo Python, quindi i singoli numeri possono differire a parità di seed. Le proprietà attese restano le stesse: il distinguitore accetta il 100% delle matrici correlate e circa lo 0% delle uniformi. Diversamente dal prototipo, la versione Java verifica che q sia primo.

## Struttura

```
pqcx1-core/                   it.pqcx1.kem (cifratura), it.pqcx1.http (HTTQ), it.pqcx1.lab (ricerca)
pqcx1-spring/                 annotazioni, filtro e client per Spring MVC
examples/pqcx1-spring-demo/   applicazione Spring Boot con @PQCXController
docs/ricerca/                 rapporto originale del prototipo V2.3
docs/HTTQ.md                  specifica del protocollo HTTQ
docs/SPRING.md                guida all'integrazione Spring
docs/PUBBLICAZIONE.md         pubblicazione su GitHub Packages e uso come dipendenza
.github/workflows/            build e test automatici, pubblicazione alle release
LICENSE                       Apache License 2.0
docs/PROGETTO.md              descrizione del progetto (base per il bando)
SECURITY.md                   limiti e politica di sicurezza
```

## Sicurezza

Leggere [SECURITY.md](SECURITY.md) prima di usare la libreria.
