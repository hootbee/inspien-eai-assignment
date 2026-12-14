package com.inspien.eai.controller;

import com.inspien.eai.domain.Order;
import com.inspien.eai.service.OrderService;
import com.inspien.eai.service.OrderService.Rejection;
import com.inspien.eai.service.OrderService.Result;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.StringJoiner;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Interface 1 entry point: POST /orders with the order XML as body.
 * Body charset comes from Content-Type (charset=...), default EUC-KR as the assignment specifies.
 * Responds with JSON: 200 (with saved/rejected lists), 400 bad input, 405, 413, 500.
 */
public class OrderController implements HttpHandler {

    private static final Logger log = Logger.getLogger(OrderController.class.getSimpleName());
    private static final int MAX_BODY_BYTES = 5 * 1024 * 1024;
    private static final Charset DEFAULT_CHARSET = Charset.forName("EUC-KR");

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            if (!"POST".equals(exchange.getRequestMethod())) {
                send(exchange, 405, error("Only POST is allowed"));
                return;
            }
            byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
            if (body.length > MAX_BODY_BYTES) {
                send(exchange, 413, error("Body larger than " + MAX_BODY_BYTES + " bytes"));
                return;
            }
            Charset charset = charsetOf(exchange.getRequestHeaders().getFirst("Content-Type"));
            Result result = orderService.receive(new String(body, charset));
            send(exchange, 200, toJson(result));
        } catch (IllegalArgumentException e) { // malformed XML or unknown charset
            send(exchange, 400, error(e.getMessage()));
        } catch (Exception e) {
            log.log(Level.SEVERE, "Order request failed", e);
            send(exchange, 500, error("Internal error, see server log"));
        } finally {
            exchange.close(); // not try-with-resources: it would close before the catch blocks reply
        }
    }

    static Charset charsetOf(String contentType) {
        if (contentType != null) {
            for (String part : contentType.split(";")) {
                String p = part.trim();
                if (p.toLowerCase().startsWith("charset=")) {
                    return Charset.forName(p.substring(8).replace("\"", "").trim());
                }
            }
        }
        return DEFAULT_CHARSET;
    }

    private static void send(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    // Small fixed shapes, so JSON is built by hand instead of adding a library.
    static String toJson(Result r) {
        StringJoiner saved = new StringJoiner(",", "[", "]");
        for (Order o : r.saved()) {
            saved.add("{\"orderId\":" + str(o.orderId()) + ",\"userId\":" + str(o.userId()) + ",\"itemId\":" + str(o.itemId()) + "}");
        }
        StringJoiner rejected = new StringJoiner(",", "[", "]");
        for (Rejection x : r.rejected()) {
            rejected.add("{\"userId\":" + str(x.userId()) + ",\"itemId\":" + str(x.itemId()) + ",\"reason\":" + str(x.reason()) + "}");
        }
        return "{\"requestId\":" + str(r.requestId())
                + ",\"receivedItems\":" + r.receivedItems()
                + ",\"savedCount\":" + r.saved().size()
                + ",\"rejectedCount\":" + r.rejected().size()
                + ",\"saved\":" + saved
                + ",\"rejected\":" + rejected + "}";
    }

    private static String error(String message) {
        return "{\"error\":" + str(message) + "}";
    }

    /** JSON string literal with escaping, or null. */
    static String str(String s) {
        if (s == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }
}
