package it.pqcx1.spring;

import it.pqcx1.http.HttqProtocol;
import it.pqcx1.http.ReplayCache;
import it.pqcx1.kem.PqcCryptoException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.time.Clock;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Locale;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

/**
 * Filtro servlet HTTQ.
 * <ul>
 *   <li>{@code GET /.well-known/httq-key}: pubblica la chiave pubblica ML-KEM del server;</li>
 *   <li>richieste con {@code Content-Type: application/httq-request}: verifica e decifra il
 *       corpo, lo passa all'applicazione come JSON normale (quindi Jackson lo legge senza
 *       modifiche), poi cifra la risposta prodotta dall'applicazione;</li>
 *   <li>tutte le altre richieste passano invariate. Gli endpoint {@link PqcxEncrypted}
 *       le rifiutano tramite {@link PqcxEnforcementInterceptor}.</li>
 * </ul>
 * Viene eseguito presto nella catena, prima di altri filtri che potrebbero leggere il corpo.
 */
public class PqcxFilter extends OncePerRequestFilter implements Ordered {

    /** Attributo di richiesta impostato quando il corpo è stato decifrato e verificato. */
    public static final String DECRYPTED_ATTRIBUTE = PqcxFilter.class.getName() + ".DECRYPTED";
    /** Header con il Content-Type del contenuto cifrato (es. application/json). */
    public static final String INNER_CONTENT_TYPE_HEADER = "Httq-Content-Type";
    public static final int MAX_REQUEST_BYTES = 1 << 20;
    private static final String DEFAULT_INNER_TYPE = "application/json";

    private final KeyPair keys;
    private final byte[] encodedPublicKey;
    private final String keyId;
    private final ReplayCache replay = new ReplayCache();
    private final Clock clock;

    public PqcxFilter(PqcxKeys keys) {
        this(keys, Clock.systemUTC());
    }

    PqcxFilter(PqcxKeys keys, Clock clock) {
        this.keys = keys.keyPair();
        this.encodedPublicKey = this.keys.getPublic().getEncoded();
        this.keyId = HttqProtocol.keyId(this.keys.getPublic());
        this.clock = clock;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 100;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if ("GET".equals(request.getMethod())
                && request.getRequestURI().equals(request.getContextPath() + HttqProtocol.KEY_PATH)) {
            serveKey(response);
            return;
        }
        if (!isHttq(request.getContentType())) {
            chain.doFilter(request, response);
            return;
        }

        byte[] sealed = request.getInputStream().readNBytes(MAX_REQUEST_BYTES + 1);
        if (sealed.length > MAX_REQUEST_BYTES) {
            response.setStatus(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
            return;
        }
        HttqProtocol.OpenedRequest opened;
        try {
            opened = HttqProtocol.openRequest(keys.getPrivate(), request.getMethod(), target(request),
                    sealed, clock, replay);
        } catch (PqcCryptoException e) {
            // Nessun dettaglio al client sul motivo del rifiuto.
            logger.debug("Richiesta HTTQ rifiutata", e);
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        String innerType = request.getHeader(INNER_CONTENT_TYPE_HEADER);
        DecryptedRequest decrypted = new DecryptedRequest(request, opened.body(),
                innerType == null || innerType.isBlank() ? DEFAULT_INNER_TYPE : innerType);
        decrypted.setAttribute(DECRYPTED_ATTRIBUTE, Boolean.TRUE);
        ContentCachingResponseWrapper buffered = new ContentCachingResponseWrapper(response);

        chain.doFilter(decrypted, buffered);

        if (response.isCommitted()) {
            // Risposta già inviata dal contenitore (es. errore gestito fuori da Spring MVC).
            return;
        }
        byte[] out;
        try {
            out = opened.sealResponse(buffered.getContentAsByteArray());
        } catch (PqcCryptoException e) {
            throw new ServletException("cifratura della risposta HTTQ non riuscita", e);
        }
        String responseType = buffered.getContentType();
        response.resetBuffer();
        if (responseType != null) {
            response.setHeader(INNER_CONTENT_TYPE_HEADER, responseType);
        }
        response.setContentType(HttqProtocol.RESPONSE_CONTENT_TYPE);
        response.setHeader("Cache-Control", "no-store");
        response.setContentLength(out.length);
        response.getOutputStream().write(out);
        response.flushBuffer();
    }

    private void serveKey(HttpServletResponse response) throws IOException {
        response.setContentType(HttqProtocol.KEY_CONTENT_TYPE);
        response.setHeader(HttqProtocol.KEY_ID_HEADER, keyId);
        response.setContentLength(encodedPublicKey.length);
        response.getOutputStream().write(encodedPublicKey);
    }

    static boolean isHttq(String contentType) {
        return contentType != null
                && contentType.toLowerCase(Locale.ROOT).startsWith(HttqProtocol.REQUEST_CONTENT_TYPE);
    }

    /** Stesso target canonico calcolato dal client: percorso grezzo (con context path) + query. */
    static String target(HttpServletRequest request) {
        String query = request.getQueryString();
        return query == null ? request.getRequestURI() : request.getRequestURI() + "?" + query;
    }

    /** Richiesta con il corpo sostituito dal testo in chiaro. */
    private static final class DecryptedRequest extends HttpServletRequestWrapper {
        private final byte[] body;
        private final String contentType;

        DecryptedRequest(HttpServletRequest request, byte[] body, String contentType) {
            super(request);
            this.body = body;
            this.contentType = contentType;
        }

        @Override
        public String getContentType() {
            return contentType;
        }

        @Override
        public int getContentLength() {
            return body.length;
        }

        @Override
        public long getContentLengthLong() {
            return body.length;
        }

        @Override
        public String getCharacterEncoding() {
            String enc = super.getCharacterEncoding();
            return enc != null ? enc : StandardCharsets.UTF_8.name();
        }

        @Override
        public String getHeader(String name) {
            if ("Content-Type".equalsIgnoreCase(name)) return contentType;
            if ("Content-Length".equalsIgnoreCase(name)) return Integer.toString(body.length);
            return super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            if ("Content-Type".equalsIgnoreCase(name) || "Content-Length".equalsIgnoreCase(name)) {
                return Collections.enumeration(Collections.singletonList(getHeader(name)));
            }
            return super.getHeaders(name);
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream in = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override public int read() { return in.read(); }
                @Override public int read(byte[] b, int off, int len) { return in.read(b, off, len); }
                @Override public boolean isFinished() { return in.available() == 0; }
                @Override public boolean isReady() { return true; }
                @Override public void setReadListener(ReadListener listener) {
                    throw new UnsupportedOperationException("lettura asincrona non supportata");
                }
            };
        }

        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(new ByteArrayInputStream(body),
                    Charset.forName(getCharacterEncoding())));
        }
    }
}
