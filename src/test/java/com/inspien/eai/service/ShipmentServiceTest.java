package com.inspien.eai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.inspien.eai.domain.Order;
import com.inspien.eai.domain.Shipment;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ShipmentServiceTest {

    private static Order order(String id, String address) {
        return Order.builder().orderId(id).userId("USER01").itemId("ITEM" + id).address(address).status("N").build();
    }

    @Test
    void createsOneShipmentPerUnshippedOrderContinuingTheIdSequence() {
        List<Shipment> plan = ShipmentService.buildNewShipments(
                List.of(order("A001", "강남구"), order("A002", "마포구"), order("A003", "용산구")),
                Set.of("A002"), // already shipped in an earlier run that failed before the status update
                "A009", "LJH00033");

        assertEquals(2, plan.size());
        assertShipment(plan.get(0), "A010", "A001", "ITEMA001", "강남구");
        assertShipment(plan.get(1), "A011", "A003", "ITEMA003", "용산구");
    }

    @Test
    void firstShipmentStartsAtA001() {
        assertEquals("A001", ShipmentService.buildNewShipments(List.of(order("A001", "강남구")), Set.of(), null, "LJH00033").get(0).getShipmentId());
    }

    private static void assertShipment(Shipment s, String shipmentId, String orderId, String itemId, String address) {
        assertEquals(shipmentId, s.getShipmentId());
        assertEquals("LJH00033", s.getApplicantKey());
        assertEquals(orderId, s.getOrderId());
        assertEquals(itemId, s.getItemId());
        assertEquals(address, s.getAddress());
    }
}
