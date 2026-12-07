package it.pqcx1.http;

/** Logica applicativa di un endpoint HTTQ: riceve il corpo in chiaro e restituisce la risposta in chiaro. */
@FunctionalInterface
public interface HttqHandler {
    byte[] handle(byte[] requestBody) throws Exception;
}
