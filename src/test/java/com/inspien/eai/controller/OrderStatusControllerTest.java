package com.inspien.eai.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class OrderStatusControllerTest {

    @Test
    void orderIdParam() {
        assertEquals("A001", OrderStatusController.orderIdParam("orderId=A001"));
        assertEquals("A002", OrderStatusController.orderIdParam("x=1&orderId=A002"));
        assertNull(OrderStatusController.orderIdParam(null));
        assertNull(OrderStatusController.orderIdParam("orderId="));
    }
}
