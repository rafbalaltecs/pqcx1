package it.pqcx1.spring.client;

import it.pqcx1.http.HttqProtocol;
import it.pqcx1.kem.PqcCryptoException;
import it.pqcx1.spring.PqcxFilter;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.PublicKey;
import java.time.Clock;
import java.util.Objects;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

/**
 * Interceptor per {@code RestClient} / {@code RestTemplate} che applica HTTQ in modo trasparente.
 * <p>
 * Jackson (2 o 3, quello configurato in Spring) serializza normalmente l'oggetto in JSON;
 * l'interceptor cifra i byte JSON prima dell'invio e decifra la risposta prima che Jackson
 * la deserializzi. Il codice applicativo lavora solo con oggetti Java.
 * <p>
 * Sicurezza: una risposta 2xx non cifrata viene rifiutata (impedisce il declassamento a
 * chiaro). Le risposte d'errore non cifrate (4xx/5xx) passano, ma il loro corpo non è
 * autenticato e non va considerato affidabile.
 */
public final class PqcxClientInterceptor implements ClientHttpRequestInterceptor {

    private static final MediaType REQUEST_TYPE = MediaType.parseMediaType(HttqProtocol.REQUEST_CONTENT_TYPE);
    private static final MediaType RESPONSE_TYPE = MediaType.parseMediaType(HttqProtocol.RESPONSE_CONTENT_TYPE);

    private final PublicKey serverKey;
    private final Clock clock;

    public PqcxClientInterceptor(PublicKey serverKey) {
        this(serverKey, Clock.systemUTC());
    }

    PqcxClientInterceptor(PublicKey serverKey, Clock clock) {
        this.serverKey = Objects.requireNonNull(serverKey, "serverKey");
        this.clock = clock;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        HttqProtocol.SealedRequest sealed;
        try {
            sealed = HttqProtocol.sealRequest(serverKey, request.getMethod().name(),
                    HttqProtocol.target(request.getURI()), body, clock);
        } catch (PqcCryptoException e) {
            throw new IOException("cifratura HTTQ non riuscita", e);
        }
        HttpHeaders headers = request.getHeaders();
        MediaType inner = headers.getContentType();
        if (inner != null) {
            headers.set(PqcxFilter.INNER_CONTENT_TYPE_HEADER, inner.toString());
        }
        headers.setContentType(REQUEST_TYPE);
        byte[] message = sealed.message();

        ClientHttpResponse response = execution.execute(request, message);

        MediaType type = response.getHeaders().getContentType();
        if (type == null || !RESPONSE_TYPE.includes(type)) {
            if (response.getStatusCode().is2xxSuccessful()) {
                response.close();
                throw new IOException("HTTQ: il server ha risposto senza cifratura");
            }
            return response;
        }
        byte[] plain;
        try (InputStream in = response.getBody()) {
            plain = sealed.openResponse(in.readAllBytes());
        } catch (PqcCryptoException e) {
            response.close();
            throw new IOException("HTTQ: risposta non autentica", e);
        }
        return new DecryptedResponse(response, plain);
    }

    /** Risposta con il corpo decifrato e il Content-Type originale (es. application/json). */
    private static final class DecryptedResponse implements ClientHttpResponse {
        private final ClientHttpResponse delegate;
        private final byte[] body;
        private final HttpHeaders headers = new HttpHeaders();

        DecryptedResponse(ClientHttpResponse delegate, byte[] body) {
            this.delegate = delegate;
            this.body = body;
            HttpHeaders original = delegate.getHeaders();
            original.forEach((name, values) -> {
                if (!HttpHeaders.CONTENT_TYPE.equalsIgnoreCase(name)
                        && !HttpHeaders.CONTENT_LENGTH.equalsIgnoreCase(name)
                        && !PqcxFilter.INNER_CONTENT_TYPE_HEADER.equalsIgnoreCase(name)) {
                    headers.addAll(name, values);
                }
            });
            String inner = original.getFirst(PqcxFilter.INNER_CONTENT_TYPE_HEADER);
            if (inner != null) {
                headers.setContentType(MediaType.parseMediaType(inner));
            }
            headers.setContentLength(body.length);
        }

        @Override
        public HttpStatusCode getStatusCode() throws IOException {
            return delegate.getStatusCode();
        }

        @Override
        public String getStatusText() throws IOException {
            return delegate.getStatusText();
        }

        @Override
        public HttpHeaders getHeaders() {
            return headers;
        }

        @Override
        public InputStream getBody() {
            return new ByteArrayInputStream(body);
        }

        @Override
        public void close() {
            delegate.close();
        }
    }
}
