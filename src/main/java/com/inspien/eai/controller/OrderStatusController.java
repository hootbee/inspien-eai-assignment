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
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Requirement 4: GET /orders/status               every order's progress, with counts per stage
 *                GET /orders/status?orderId=A001  one order
 */
@RestController
@RequiredArgsConstructor
public class OrderStatusController {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** Response body, turned into JSON by Spring (Jackson reads the getters). */
    @Getter
    @AllArgsConstructor
    public static class StatusResponse {
        private final int total;
        private final Map<String, Long> countByStage;
        private final String ftpError;
        private final List<OrderView> orders;
    }

    @Getter
    @AllArgsConstructor
    public static class OrderView {
        private final String orderId;
        private final String userId;
        private final String itemId;
        private final String receivedAt;
        private final String status;
        private final ReceiptView receipt;
        private final ShipmentView shipment; // null until the order is shipped
        private final String stage;
    }

    @Getter
    @AllArgsConstructor
    public static class ReceiptView {
        private final String file;
        private final Boolean uploaded;
    }

    @Getter
    @AllArgsConstructor
    public static class ShipmentView {
        private final String shipmentId;
        private final String createdAt;
    }

    private final OrderStatusService statusService;

    @GetMapping("/orders/status")
    public StatusResponse status(@RequestParam(required = false) String orderId) {
        Report report = statusService.report(orderId == null || orderId.isBlank() ? null : orderId);
        List<OrderView> orders = report.getOrders().stream().map(OrderStatusController::toView).toList();
        return new StatusResponse(orders.size(), report.countByStage(), report.getFtpError(), orders);
    }

    private static OrderView toView(OrderStatus s) {
        Order o = s.getOrder();
        Shipment sh = s.getShipment();
        return new OrderView(o.getOrderId(), o.getUserId(), o.getItemId(), format(o.getCreateTime()), o.getStatus(),
                new ReceiptView(s.getReceiptFile(), s.getReceiptUploaded()),
                sh == null ? null : new ShipmentView(sh.getShipmentId(), format(sh.getCreateDate())),
                s.stage());
    }

    private static String format(LocalDateTime time) {
        return time == null ? null : DATE_TIME.format(time);
    }
}
