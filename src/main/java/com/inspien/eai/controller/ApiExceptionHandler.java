package com.inspien.eai.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Turns exceptions from any controller into {"error": "..."} JSON:
 *   400  bad input: malformed XML, unknown or wrong charset, missing body
 *   4xx  Spring MVC errors that carry their own status (405 wrong method, 413 too large, ...)
 *   500  anything else; details stay in the server log, not in the response
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    public record ErrorBody(String error) {}

    @ExceptionHandler({IllegalArgumentException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<ErrorBody> badRequest(Exception e) {
        return ResponseEntity.badRequest().body(new ErrorBody(e.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorBody> other(Exception e) {
        if (e instanceof ErrorResponse spring) { // e.g. HttpRequestMethodNotSupportedException, ResponseStatusException
            return ResponseEntity.status(spring.getStatusCode()).body(new ErrorBody(spring.getBody().getDetail()));
        }
        log.error("Request failed", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new ErrorBody("Internal error, see server log"));
    }
}
