package com.inspien.eai.controller;

import com.inspien.eai.domain.Order;
import com.inspien.eai.domain.Shipment;
import com.inspien.eai.service.OrderStatusService.OrderStatus;
import com.inspien.eai.service.OrderStatusService.Report;
import com.inspien.eai.service.OrderStatusService;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Requirement 4: GET /orders/status               every order's progress, with counts per stage
 *                GET /orders/status?orderId=A001  one order
 */
@RestController
public class OrderStatusController {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** Response body, turned into JSON by Spring (Jackson). shipment is null until the order is shipped. */
    public record StatusResponse(int total, Map<String, Long> countByStage, String ftpError, List<OrderView> orders) {}

    public record OrderView(String orderId, String userId, String itemId, String receivedAt, String status,
                            ReceiptView receipt, ShipmentView shipment, String stage) {}

    public record ReceiptView(String file, Boolean uploaded) {}

    public record ShipmentView(String shipmentId, String createdAt) {}

    private final OrderStatusService statusService;

    public OrderStatusController(OrderStatusService statusService) {
        this.statusService = statusService;
    }

    @GetMapping("/orders/status")
    public StatusResponse status(@RequestParam(required = false) String orderId) {
        Report report = statusService.report(orderId == null || orderId.isBlank() ? null : orderId);
        List<OrderView> orders = report.orders().stream().map(OrderStatusController::toView).toList();
        return new StatusResponse(orders.size(), report.countByStage(), report.ftpError(), orders);
    }

    private static OrderView toView(OrderStatus s) {
        Order o = s.order();
        Shipment sh = s.shipment();
        return new OrderView(o.orderId(), o.userId(), o.itemId(), format(o.createTime()), o.status(),
                new ReceiptView(s.receiptFile(), s.receiptUploaded()),
                sh == null ? null : new ShipmentView(sh.shipmentId(), format(sh.createDate())),
                s.stage());
    }

    private static String format(LocalDateTime time) {
        return time == null ? null : DATE_TIME.format(time);
    }
}
