# Pubblicazione su GitHub Packages

| | |
|---|---|
| groupId | `io.github.rafbalaltecs` |
| Moduli pubblicati | `pqcx1-core`, `pqcx1-spring` (con sorgenti e Javadoc) |
| Repository Maven | `https://maven.pkg.github.com/rafbalaltecs/pqcx1` |
| Licenza | Apache 2.0 |

## A. Prima pubblicazione (da fare una volta)

1. Su GitHub crea il repository **`rafbalaltecs/pqcx1`** (vuoto, senza README). Se scegli un altro nome, cambia `pqcx1` negli URL di `pom.xml`.
2. Dalla cartella del progetto:

```powershell
git init -b main
```

```powershell
git add .
```

```powershell
git commit -m "PQC-X1 0.1.0: core, HTTQ, integrazione Spring"
```

```powershell
git remote add origin https://github.com/rafbalaltecs/pqcx1.git
```

```powershell
git push -u origin main
```

3. Su GitHub: **Releases → Draft a new release**, tag **`v0.1.0`**, pubblica.
4. Il workflow `.github/workflows/publish.yml` esegue tutti i test (Spring Boot 4 e 3.5) e pubblica la versione `0.1.0`. Usa il token automatico di GitHub Actions: non serve salvare token personali.

Per ogni nuova versione basta una nuova release (`v0.1.1`, `v0.2.0`, …).

> Una release è visibile a chi ha accesso al repository. Se il repository è pubblico, codice e pacchetti sono pubblici.

## B. Come la usano gli altri progetti

GitHub Packages richiede l'autenticazione anche per scaricare i pacchetti pubblici.

**1. Token.** Ogni sviluppatore crea un *Personal access token (classic)* su GitHub con il solo permesso `read:packages`.

**2. `~/.m2/settings.xml`** dello sviluppatore:

```xml
<settings>
  <servers>
    <server>
      <id>github-pqcx1</id>
      <username>NOME_UTENTE_GITHUB</username>
      <password>TOKEN_CON_READ_PACKAGES</password>
    </server>
  </servers>
</settings>
```

**3. `pom.xml`** del progetto:

```xml
<repositories>
  <repository>
    <id>github-pqcx1</id>
    <url>https://maven.pkg.github.com/rafbalaltecs/pqcx1</url>
  </repository>
</repositories>

<dependencies>
  <dependency>
    <groupId>io.github.rafbalaltecs</groupId>
    <artifactId>pqcx1-spring</artifactId>
    <version>0.1.0</version>
  </dependency>
</dependencies>
```

`pqcx1-spring` porta con sé `pqcx1-core`. Spring e Jackson non vengono imposti: si usano quelli del progetto (Spring Boot 3.5+ o 4.x).

## C. Solo su questo PC

```powershell
mvn install
```

Installa i moduli in `~/.m2`. Qualunque progetto locale li trova con la dipendenza del punto B, senza `<repositories>`.

## Passi successivi

- Se in futuro serve la dipendenza senza token, la strada è **Maven Central**. Il groupId `io.github.rafbalaltecs` è già adatto: Sonatype lo verifica tramite l'account GitHub. Servono però un account Sonatype e la firma GPG, e le versioni pubblicate non si possono più cancellare.
- Consiglio: arrivare a Maven Central solo dopo una revisione crittografica indipendente (vedi [SECURITY.md](../SECURITY.md)).
