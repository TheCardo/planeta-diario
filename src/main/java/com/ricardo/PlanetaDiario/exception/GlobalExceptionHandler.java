package com.ricardo.PlanetaDiario.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler({UsuarioDuplicadoException.class, DataIntegrityViolationException.class})
    public ResponseEntity<Map<String, String>> duplicado(Exception ex) {
        String msg = ex instanceof UsuarioDuplicadoException ? ex.getMessage() : "E-mail já em uso";
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", msg));
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<Map<String, String>> credenciais(BadCredentialsException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> validacao(MethodArgumentNotValidException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", "Dados inválidos"));
    }

    // Falha/429 da GNews: resposta tratada, nunca 500.
    @ExceptionHandler(RestClientException.class)
    public ResponseEntity<Map<String, String>> gnews(RestClientException ex) {
        HttpStatus status = HttpStatus.SERVICE_UNAVAILABLE;
        if (ex instanceof RestClientResponseException r && r.getStatusCode().value() == 429) {
            status = HttpStatus.TOO_MANY_REQUESTS;
        }
        return ResponseEntity.status(status).body(Map.of("message", "Serviço de notícias indisponível"));
    }
}
