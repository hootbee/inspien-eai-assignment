package com.inspien.eai.dto;

import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class StatusResponse {

    private final int total;
    private final Map<String, Long> countByStage;
    private final String ftpError;
    private final List<OrderView> orders;

    @Getter
    @AllArgsConstructor
    public static class OrderView {
        private final String orderId;
        private final String userId;
        private final String itemId;
        private final String receivedAt;
        private final String status;
        private final ReceiptView receipt;
        private final ShipmentView shipment;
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
}
