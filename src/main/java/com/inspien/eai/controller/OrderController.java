package com.inspien.eai.controller;

import com.inspien.eai.dto.ReceiveResponse;
import com.inspien.eai.service.OrderService;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Interface 1 entry point: POST /orders with the order XML as body.
 *
 * The body is read as a raw stream and decoded here, not by Spring: the charset comes from
 * Content-Type (charset=...), default EUC-KR as the assignment specifies, and decoding is strict.
 * Errors become JSON through ApiExceptionHandler: 400 bad input, 405, 409, 413, 500.
 */
@RestController
@RequiredArgsConstructor
public class OrderController {

    private static final int MAX_BODY_BYTES = 5 * 1024 * 1024;
    private static final Charset DEFAULT_CHARSET = Charset.forName("EUC-KR");

    private final OrderService orderService;

    @PostMapping("/orders")
    public ReceiveResponse receive(InputStream bodyStream,
                                   @RequestHeader(value = "Content-Type", required = false) String contentType) throws IOException {
        byte[] body = bodyStream.readNBytes(MAX_BODY_BYTES + 1); // never read more than the limit into memory
        if (body.length > MAX_BODY_BYTES) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Body larger than " + MAX_BODY_BYTES + " bytes");
        }
        return orderService.receiveOrders(decode(body, charsetOf(contentType)));
    }

    /**
     * Strict decoding: bytes that are not valid in the charset are rejected (400) instead of
     * silently becoming "?" characters, because garbled data saved to ORDER_TB cannot be deleted.
     */
    static String decode(byte[] body, Charset charset) {
        try {
            String text = charset.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            return text.startsWith("\uFEFF") ? text.substring(1) : text; // drop a UTF-8 byte order mark
        } catch (CharacterCodingException e) {
            throw new IllegalArgumentException("Body is not valid " + charset.name() + ", set charset in Content-Type");
        }
    }

    /** "application/xml; charset=UTF-8" -> UTF-8. No charset -> EUC-KR. Unknown charset -> IllegalArgumentException (400). */
    static Charset charsetOf(String contentType) {
        if (contentType != null) {
            for (String part : contentType.split(";")) {
                String p = part.trim();
                if (p.toLowerCase().startsWith("charset=")) {
                    String name = p.substring(8).replace("\"", "").trim();
                    try {
                        return Charset.forName(name);
                    } catch (IllegalArgumentException e) { // unknown or illegal charset name
                        throw new IllegalArgumentException("Unsupported charset: " + name);
                    }
                }
            }
        }
        return DEFAULT_CHARSET;
    }
}
