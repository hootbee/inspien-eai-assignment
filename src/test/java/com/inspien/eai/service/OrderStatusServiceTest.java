package com.inspien.eai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.inspien.eai.domain.Order;
import com.inspien.eai.domain.Shipment;
import com.inspien.eai.service.OrderStatusService.OrderStatus;
import org.junit.jupiter.api.Test;

class OrderStatusServiceTest {

    private static Order order(String status) {
        return Order.builder().orderId("A001").userId("USER01").itemId("ITEM01").status(status).build();
    }

    private static final Shipment SHIPMENT = Shipment.builder().shipmentId("A001").orderId("A001").build();

    @Test
    void stageShowsWhatIsStillMissing() {
        assertEquals("COMPLETED", new OrderStatus(order("Y"), "f.xml", true, SHIPMENT).stage());
        assertEquals("WAITING RECEIPT, SHIPMENT", new OrderStatus(order("N"), "f.xml", false, null).stage());
        assertEquals("WAITING RECEIPT(unknown)", new OrderStatus(order("Y"), "f.xml", null, SHIPMENT).stage());
        // shipment registered but the status update has not happened yet
        assertEquals("WAITING STATUS_UPDATE", new OrderStatus(order("N"), "f.xml", true, SHIPMENT).stage());
    }
}
