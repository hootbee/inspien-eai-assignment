package com.inspien.eai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.inspien.eai.domain.Order;
import com.inspien.eai.domain.Shipment;
import org.junit.jupiter.api.Test;

class OrderStatusServiceTest {

    private static Order order(String status) {
        return Order.builder().orderId("A001").userId("USER01").itemId("ITEM01").status(status).build();
    }

    private static final Shipment SHIPMENT = Shipment.builder().shipmentId("A001").orderId("A001").build();

    @Test
    void stageShowsWhatIsStillMissing() {
        assertEquals("COMPLETED", OrderStatusService.decideStage(order("Y"), true, SHIPMENT));
        assertEquals("WAITING RECEIPT, SHIPMENT", OrderStatusService.decideStage(order("N"), false, null));
        assertEquals("WAITING RECEIPT(unknown)", OrderStatusService.decideStage(order("Y"), null, SHIPMENT));
        // shipment registered but the status update has not happened yet
        assertEquals("WAITING STATUS_UPDATE", OrderStatusService.decideStage(order("N"), true, SHIPMENT));
    }
}
