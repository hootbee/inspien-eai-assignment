package com.inspien.eai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.inspien.eai.domain.Order;
import com.inspien.eai.domain.Shipment;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ShipmentServiceTest {

    private static Order order(String id, String address) {
        return new Order(id, "USER01", "ITEM" + id, "김철수", address, "펜", "1000", "N", null);
    }

    @Test
    void createsOneShipmentPerUnshippedOrderContinuingTheIdSequence() {
        List<Shipment> plan = ShipmentService.plan(
                List.of(order("A001", "강남구"), order("A002", "마포구"), order("A003", "용산구")),
                Set.of("A002"), // already shipped in an earlier run that failed before the status update
                "A009");

        assertEquals(List.of(
                new Shipment("A010", "A001", "ITEMA001", "강남구", null),
                new Shipment("A011", "A003", "ITEMA003", "용산구", null)), plan);
    }

    @Test
    void firstShipmentStartsAtA001() {
        assertEquals("A001", ShipmentService.plan(List.of(order("A001", "강남구")), Set.of(), null).get(0).shipmentId());
    }
}
