package com.inspien.eai.dto;

import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Getter;

/** Response of GET /orders/status. ftpError is null when the receipt check worked. */
@Getter
@AllArgsConstructor
public class StatusResponse {

    private final int total;
    private final Map<String, Long> countByStage;
    private final String ftpError;
    private final List<OrderView> orders;

    /** One order's progress. stage is COMPLETED or what the order still waits for. */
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

    /** uploaded is null when the FTP server could not be reached. */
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
}
