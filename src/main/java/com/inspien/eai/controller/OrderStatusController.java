package com.inspien.eai.controller;

import static com.inspien.eai.controller.Http.error;
import static com.inspien.eai.controller.Http.send;
import static com.inspien.eai.controller.Http.str;

import com.inspien.eai.domain.Order;
import com.inspien.eai.domain.Shipment;
import com.inspien.eai.service.OrderStatusService;
import com.inspien.eai.service.OrderStatusService.OrderStatus;
import com.inspien.eai.service.OrderStatusService.Report;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.StringJoiner;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Requirement 4: GET /orders/status         every order's progress, with counts per stage
 *                GET /orders/status?orderId=A001  one order
 */
public class OrderStatusController implements HttpHandler {

    private static final Logger log = Logger.getLogger(OrderStatusController.class.getSimpleName());
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final OrderStatusService statusService;

    public OrderStatusController(OrderStatusService statusService) {
        this.statusService = statusService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            if (!"GET".equals(exchange.getRequestMethod())) {
                send(exchange, 405, error("Only GET is allowed"));
                return;
            }
            send(exchange, 200, toJson(statusService.report(orderIdParam(exchange.getRequestURI().getQuery()))));
        } catch (Exception e) {
            log.log(Level.SEVERE, "Status request failed", e);
            send(exchange, 500, error("Internal error, see server log"));
        } finally {
            exchange.close();
        }
    }

    /** "orderId=A001" -> "A001"; anything else -> null (all orders). */
    static String orderIdParam(String query) {
        if (query != null) {
            for (String pair : query.split("&")) {
                if (pair.startsWith("orderId=") && pair.length() > 8) {
                    return pair.substring(8);
                }
            }
        }
        return null;
    }

    static String toJson(Report report) {
        StringJoiner counts = new StringJoiner(",", "{", "}");
        for (Map.Entry<String, Long> e : report.countByStage().entrySet()) {
            counts.add(str(e.getKey()) + ":" + e.getValue());
        }
        StringJoiner orders = new StringJoiner(",", "[", "]");
        for (OrderStatus s : report.orders()) {
            Order o = s.order();
            Shipment sh = s.shipment();
            orders.add("{\"orderId\":" + str(o.orderId())
                    + ",\"userId\":" + str(o.userId())
                    + ",\"itemId\":" + str(o.itemId())
                    + ",\"receivedAt\":" + str(o.createTime() == null ? null : DATE_TIME.format(o.createTime()))
                    + ",\"status\":" + str(o.status())
                    + ",\"receipt\":{\"file\":" + str(s.receiptFile()) + ",\"uploaded\":" + s.receiptUploaded() + "}"
                    + ",\"shipment\":" + (sh == null ? "null" : "{\"shipmentId\":" + str(sh.shipmentId())
                            + ",\"createdAt\":" + str(sh.createDate() == null ? null : DATE_TIME.format(sh.createDate())) + "}")
                    + ",\"stage\":" + str(s.stage()) + "}");
        }
        return "{\"total\":" + report.orders().size()
                + ",\"countByStage\":" + counts
                + ",\"ftpError\":" + str(report.ftpError())
                + ",\"orders\":" + orders + "}";
    }
}
