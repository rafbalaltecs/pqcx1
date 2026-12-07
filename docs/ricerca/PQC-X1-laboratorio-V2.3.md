# PQC-X1 — laboratorio V2.3

**Stato: prototipo di ricerca didattico, non sicuro e non certificato.**

PQC-X1 esplora una matrice a blocchi della forma

\[
A_c = \begin{pmatrix}X & Y\\ Z & W\end{pmatrix},
\qquad W = X+Y+Z \pmod q,
\]

dove X, Y e Z sono matrici r×r. La dimensione di A_c è 2r×2r.

## Avvertenza fondamentale

Questa costruzione **non è un algoritmo post-quantistico pronto all'uso**. La relazione fra i blocchi è pubblica e rende la distribuzione di A_c distinguibile da una matrice uniforme generica. Non è stata stabilita una riduzione di sicurezza a LWE standard, né una prova di sicurezza per il problema candidato CLWE-X1. Non usare il prototipo per cifrare dati reali, custodire chiavi o proteggere comunicazioni.

## Proprietà matematiche già determinate

Vettorializzando i quattro blocchi, si può scrivere il vincolo lineare

\[
H v=0,\qquad H=[-I\; -I\; -I\; I].
\]

Qui H agisce sul vettore concatenato dei blocchi, non direttamente sulla matrice A_c. Il rango di H è r² e la dimensione del suo nucleo è 3r². La famiglia contiene q^(3r²) matrici su q^(4r²) possibili quadruple di blocchi.

Di conseguenza, il test pubblico che controlla W=X+Y+Z riconosce la famiglia costruita. La distanza statistica totale fra questa distribuzione vincolata e la distribuzione uniforme sull'intero spazio delle quadruple è 1−q^(−r²). Questo distingue le distribuzioni delle matrici; **non dimostra, da solo, il recupero del segreto**.

La dipendenza fra blocchi non implica automaticamente che A_c abbia rango inferiore a 2r. Il rango va misurato separatamente.

## Cosa esegue il laboratorio

Il file `pqc_x1_lab.py` esegue:

1. generazione di matrici correlate e matrici uniformi;
2. verifica del vincolo a blocchi;
3. calcolo del rango su F_q tramite eliminazione di Gauss;
4. confronto empirico degli istogrammi di rango e delle frequenze di rango pieno;
5. test del distinguitore strutturale su entrambe le distribuzioni;
6. ricerca esaustiva del segreto su una sola istanza toy molto piccola, con segreto ed errore limitati a (-1, 0, 1).

La ricerca esaustiva toy ha complessità esponenziale nel numero di componenti del segreto. È inclusa per verificare la meccanica dell'esperimento, non per stimare la sicurezza di parametri realistici.

## Come eseguire

È richiesto Python 3.10 o successivo. Lo script usa solo la libreria standard.

```bash
python pqc_x1_lab.py
```

Parametri personalizzabili:

```bash
python pqc_x1_lab.py --seed 20261206 --q 3329 --r 8 --trials 300
```

Per interpretare il rango come rango su un campo finito, q deve essere primo. Lo script controlla che q sia dispari, ma non effettua un test di primalità: scegliere un q primo noto.

## Esecuzione di riferimento

Configurazione eseguita per questo rapporto: seed=20261206, q=3329, r=8, dimensione=16×16, prove=300.

### Risultati osservati

- Frequenza di rango pieno per matrici correlate: **1.000**
- Frequenza di rango pieno per matrici uniformi: **0.997**
- Accettazione del distinguitore su matrici correlate: **1.000**
- Accettazione del distinguitore su matrici uniformi: **0.000**
- Istogramma dei ranghi, correlate: `{16: 300}`
- Istogramma dei ranghi, uniformi: `{15: 1, 16: 299}`

Istanza toy di recupero:
- dimensione: 4×4, q=101
- dominio del segreto: [-1, 0, 1]^n
- dominio dell'errore: [-1, 0, 1]^m
- segreto vero presente fra i candidati compatibili: **True**
- candidati trovati (con conteggio limitato a 101): 1

I numeri sono il risultato di una singola esecuzione deterministica con il seed indicato. Non sono una stima di sicurezza e non sostituiscono analisi teoriche o campagne statistiche più ampie.

## Interpretazione e limiti

### Risultato strutturale

Il vincolo è una caratteristica pubblica e verificabile. Un avversario può distinguere la distribuzione di A_c da una matrice uniforme senza conoscere il segreto. Quindi non è corretto trattare A_c come una matrice LWE uniformemente casuale.

### Rango

Il rango pieno è una proprietà algebrica utile, ma non certifica la durezza del problema di recupero del segreto. Anche una matrice a rango pieno può avere struttura sfruttabile.

### Recupero del segreto

L'esperimento toy esplora soltanto un dominio minuscolo. Il successo o il fallimento di questa ricerca dipende dai parametri e dal rumore scelti e non consente estrapolazioni affidabili a dimensioni grandi.

### Sicurezza post-quantistica

Non è stata dimostrata:
- una riduzione da CLWE-X1 a LWE, Module-LWE o Ring-LWE;
- una riduzione worst-case/average-case;
- la resistenza ad attacchi classici o quantistici;
- la sicurezza di un KEM o di uno schema di cifratura completo costruito su questa matrice.

Per applicazioni reali, usare standard pubblicati e analizzati, ad esempio ML-KEM secondo FIPS 203, invece di questo prototipo.

## Prossimi passi scientifici consigliati

1. Definire in modo completo distribuzione di A, segreto, rumore, dimensioni e gioco di sicurezza.
2. Verificare se la struttura induce trasformazioni algebriche o relazioni lineari aggiuntive sfruttabili.
3. Separare rigorosamente distinguitori sulla distribuzione di A da attacchi ai campioni (A, As+e).
4. Implementare baseline LWE standard con gli stessi parametri e confronti controllati.
5. Analizzare attacchi primal, dual, BKW e varianti strutturali pertinenti, senza attribuire livelli di sicurezza finché l'analisi non è conclusa.
6. Richiedere revisione crittografica indipendente prima di qualsiasi affermazione di sicurezza.

## File

- `pqc_x1_lab.py`: codice del laboratorio riproducibile.
- `README.md`: descrizione, risultati, interpretazione e istruzioni.
