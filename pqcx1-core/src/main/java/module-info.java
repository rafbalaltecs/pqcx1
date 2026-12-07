/**
 * PQC-X1.
 * <ul>
 *   <li>{@code it.pqcx1.kem}: API stabile di cifratura ibrida basata su ML-KEM (FIPS 203).</li>
 *   <li>{@code it.pqcx1.http}: HTTQ, cifratura post-quantistica end-to-end del contenuto
 *       HTTP, sopra HTTPS (prototipo).</li>
 *   <li>{@code it.pqcx1.lab}: laboratorio di ricerca sulla costruzione PQC-X1.
 *       SPERIMENTALE, NON SICURO: non usarlo per proteggere dati.</li>
 * </ul>
 */
module it.pqcx1 {
    // transitive: HttpClient e HttpServer compaiono nell'API pubblica di it.pqcx1.http
    requires transitive java.net.http;
    requires transitive jdk.httpserver;

    exports it.pqcx1.kem;
    exports it.pqcx1.http;
    exports it.pqcx1.lab;
}
