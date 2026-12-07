package it.pqcx1.spring;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Impedisce che un endpoint {@link PqcxEncrypted} (o di un {@link PQCXController}) venga
 * chiamato senza cifratura: senza questo controllo un client potrebbe inviare JSON in chiaro
 * e ricevere la risposta in chiaro.
 */
public class PqcxEnforcementInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (handler instanceof HandlerMethod method
                && requiresEncryption(method)
                && request.getAttribute(PqcxFilter.DECRYPTED_ATTRIBUTE) == null) {
            response.setStatus(HttpServletResponse.SC_UNSUPPORTED_MEDIA_TYPE);
            response.setHeader("Accept", "application/httq-request");
            return false;
        }
        return true;
    }

    static boolean requiresEncryption(HandlerMethod method) {
        return AnnotatedElementUtils.hasAnnotation(method.getMethod(), PqcxEncrypted.class)
                || AnnotatedElementUtils.hasAnnotation(method.getBeanType(), PqcxEncrypted.class);
    }
}
