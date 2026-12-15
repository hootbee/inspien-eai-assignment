package com.inspien.eai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.inspien.eai.domain.Order;
import com.inspien.eai.domain.Shipment;
import com.inspien.eai.service.OrderStatusService.OrderStatus;
import org.junit.jupiter.api.Test;

class OrderStatusServiceTest {

    private static Order order(String status) {
        return new Order("A001", "USER01", "ITEM01", "김철수", "강남구", "펜", "1000", status, null);
    }

    private static final Shipment SHIPMENT = new Shipment("A001", "A001", "ITEM01", "강남구", null);

    @Test
    void stageShowsWhatIsStillMissing() {
        assertEquals("COMPLETED", new OrderStatus(order("Y"), "f.xml", true, SHIPMENT).stage());
        assertEquals("WAITING RECEIPT, SHIPMENT", new OrderStatus(order("N"), "f.xml", false, null).stage());
        assertEquals("WAITING RECEIPT(unknown)", new OrderStatus(order("Y"), "f.xml", null, SHIPMENT).stage());
        // shipment registered but the status update has not happened yet
        assertEquals("WAITING STATUS_UPDATE", new OrderStatus(order("N"), "f.xml", true, SHIPMENT).stage());
    }
}
