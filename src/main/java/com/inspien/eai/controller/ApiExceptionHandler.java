package com.inspien.eai.controller;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Turns exceptions from any controller into {"error": "..."} JSON:
 *   400  bad input: malformed XML, unknown or wrong charset, missing body
 *   409  two order requests picked the same ORDER_ID at once; the later one was rolled back
 *   4xx  Spring MVC errors that carry their own status (405 wrong method, 413 too large, ...)
 *   500  anything else; details stay in the server log, not in the response
 */
@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler {

    @Getter
    @AllArgsConstructor
    public static class ErrorBody {
        private final String error;
    }

    @ExceptionHandler({IllegalArgumentException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<ErrorBody> badRequest(Exception e) {
        return ResponseEntity.badRequest().body(new ErrorBody(e.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorBody> conflict(DataIntegrityViolationException e) {
        log.warn("Order request rolled back on a DB constraint: {}", e.getMostSpecificCause().getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorBody("Another order request was being saved at the same time. Nothing was saved, send it again."));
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
