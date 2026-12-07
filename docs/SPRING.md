# Integrazione Spring: `@PQCXController`

Il modulo `pqcx1-spring` porta HTTQ (ML-KEM-768 + AES-256-GCM, vedi [HTTQ.md](HTTQ.md)) nei controller Spring MVC. Il codice del controller resta identico a un normale `@RestController`.

## Compatibilità verificata

| Spring Boot | Spring Framework | Jackson | Test end-to-end |
|---|---|---|---|
| 4.2.0 | 7.1.0 | 3.1.8 (`tools.jackson`) | 9/9 superati |
| 3.5.16 | 6.2.19 | 2.21.4 (`com.fasterxml.jackson`) | 9/9 superati |

Il modulo è compilato sulla generazione più vecchia (Spring 6.2) e usa solo API presenti in entrambe. Non dipende da Spring Boot: funziona anche in un'applicazione Spring MVC senza Boot. Richiede Java 25.

## 1. Dipendenza

```xml
<dependency>
    <groupId>io.github.rafbalaltecs</groupId>
    <artifactId>pqcx1-spring</artifactId>
    <version>0.1.0</version>
</dependency>
```

Repository e credenziali per scaricarla da GitHub Packages: [PUBBLICAZIONE.md](PUBBLICAZIONE.md).

## 2. Attivazione e chiavi

```java
@SpringBootApplication
@EnablePQCX
public class Applicazione {

    @Bean
    PqcxKeys pqcxKeys() {
        return PqcxKeys.loadOrCreate(Path.of("/etc/mia-app/httq"));  // oppure PqcxKeys.of(keyPair)
    }
}
```

Senza un bean `PqcxKeys` viene generata una chiave temporanea, con un avviso nel log.

## 3. Controller cifrato

```java
@PQCXController
@RequestMapping("/api/pagamenti")
public class PagamentiController {

    @PostMapping
    public EsitoPagamento crea(@RequestBody RichiestaPagamento richiesta) { ... }

    @GetMapping("/{id}")
    public EsitoPagamento leggi(@PathVariable String id) { ... }
}
```

Per cifrare solo alcuni metodi di un controller esistente: `@PqcxEncrypted` sul metodo.

| Annotazione | Dove | Effetto |
|---|---|---|
| `@EnablePQCX` | classe di configurazione | Registra filtro, controllo endpoint e pubblicazione della chiave |
| `@PQCXController` | classe | `@RestController` con tutti gli endpoint cifrati |
| `@PqcxEncrypted` | classe o metodo | Richiede la cifratura su un controller qualunque |

## 4. Jackson

La cifratura avviene **sui byte JSON**, prima della lettura e dopo la scrittura di Jackson:

```
Client:  oggetto ─Jackson─▶ JSON ─cifra─▶ ║ rete ║ ─decifra─▶ JSON ─Jackson─▶ oggetto  :Server
```

Per questo:
- si usa l'`ObjectMapper`/`JsonMapper` già configurato nell'applicazione, con tutte le sue impostazioni;
- le annotazioni (`@JsonProperty`, `@JsonFormat`, `@JsonInclude`, …) funzionano come sempre; i test lo verificano;
- i DTO con le annotazioni di `com.fasterxml.jackson.annotation` funzionano sia con Jackson 2 sia con Jackson 3, perché Jackson 3 ha mantenuto quel package per le annotazioni;
- non serve alcun serializzatore personalizzato.

## 5. Client Spring

```java
PublicKey key = PqcxRestClient.fetchServerKey(URI.create("https://api.esempio.it"));
RestClient client = PqcxRestClient.builder("https://api.esempio.it", key).build();

EsitoPagamento esito = client.post().uri("/api/pagamenti")
        .contentType(MediaType.APPLICATION_JSON)
        .body(new RichiestaPagamento(...))
        .retrieve()
        .body(EsitoPagamento.class);
```

`PqcxClientInterceptor` si può aggiungere anche a un `RestTemplate` o a un `RestClient.Builder` esistente.

## Comportamento

| Situazione | Risposta |
|---|---|
| Richiesta HTTQ valida verso `@PQCXController` | Risposta cifrata (`application/httq-response`), stato HTTP originale |
| JSON in chiaro verso `@PQCXController` | `415 Unsupported Media Type` |
| Richiesta HTTQ manomessa, ripetuta o scaduta | `400`, senza dettagli |
| JSON in chiaro verso un controller normale | Invariato |
| Client riceve un 2xx non cifrato | Il client lo rifiuta (protezione dal declassamento) |

## Limiti

- Gli errori gestiti dal contenitore servlet (es. `ResponseStatusException` → pagina `/error` di Boot) arrivano **in chiaro** al client, con il solo stato HTTP e un corpo d'errore generico. Il client li tratta come errori e non come dati.
- Il corpo massimo è 1 MiB. Non sono supportati streaming, upload multipart e WebFlux.
- Le richieste GET verso endpoint cifrati devono portare un corpo HTTQ (anche vuoto). `PqcxRestClient` lo fa automaticamente usando il client HTTP del JDK.
- La cache anti-replay è locale: con più istanze serve una cache condivisa.

## Demo

```powershell
mvn -pl examples/pqcx1-spring-demo -am package
java -jar examples\pqcx1-spring-demo\target\pqcx1-spring-demo-0.1.0-SNAPSHOT.jar
```

In un secondo terminale, con l'applicazione avviata:

```powershell
java -cp examples\pqcx1-spring-demo\target\pqcx1-spring-demo-0.1.0-SNAPSHOT.jar "-Dloader.main=it.pqcx1.demo.ClienteDemo" org.springframework.boot.loader.launch.PropertiesLauncher
```

Test con un'altra versione di Spring Boot:

```powershell
mvn -pl examples/pqcx1-spring-demo -am verify "-Dspring-boot.version=3.5.16"
```
